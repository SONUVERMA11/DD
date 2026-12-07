package com.sonu.dd.core.torrent

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.libtorrent4j.AddTorrentParams
import org.libtorrent4j.AlertListener
import org.libtorrent4j.SessionHandle
import org.libtorrent4j.SessionManager
import org.libtorrent4j.SessionParams
import org.libtorrent4j.SettingsPack
import org.libtorrent4j.Sha1Hash
import org.libtorrent4j.TorrentFlags
import org.libtorrent4j.TorrentHandle
import org.libtorrent4j.TorrentInfo
import org.libtorrent4j.TorrentStatus
import org.libtorrent4j.Vectors
import org.libtorrent4j.alerts.AddTorrentAlert
import org.libtorrent4j.alerts.Alert
import org.libtorrent4j.alerts.AlertType
import org.libtorrent4j.alerts.FileErrorAlert
import org.libtorrent4j.alerts.MetadataReceivedAlert
import org.libtorrent4j.alerts.SaveResumeDataAlert
import org.libtorrent4j.alerts.TorrentErrorAlert
import org.libtorrent4j.alerts.TorrentFinishedAlert
import org.libtorrent4j.swig.error_code
import org.libtorrent4j.swig.libtorrent
import org.libtorrent4j.swig.settings_pack
import org.libtorrent4j.swig.torrent_flags_t
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** Live state of one torrent, published once a second. Keyed by lowercase v1 info-hash. */
data class TorrentDownloadInfo(
    val id: String,
    val name: String,
    val totalSize: Long,
    val downloadedSize: Long,
    val downloadSpeed: Long,
    val uploadSpeed: Long,
    val seeds: Int,
    val peers: Int,
    val connections: Int,
    val progress: Float,
    val savePath: String,
    val state: TorrentDownloadState,
    val eta: Long,
    val sequential: Boolean,
    val hasMetadata: Boolean,
    val files: List<String> = emptyList(),
    val primaryFile: String? = null,
    val error: String? = null,
)

enum class TorrentDownloadState {
    FETCHING_METADATA,
    CHECKING,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    SEEDING,
    ERROR,
}

sealed interface EngineEvent {
    data class Added(val id: String) : EngineEvent
    data class MetadataReceived(val id: String) : EngineEvent
    data class Finished(val id: String) : EngineEvent
    data class Error(val id: String, val message: String) : EngineEvent
}

/** User-tunable engine settings (all free; no external services). */
data class EngineSettings(
    val downloadLimitKb: Int = 0,
    val uploadLimitKb: Int = 0,
    val maxConnections: Int = 500,
    val maxActiveDownloads: Int = 4,
    val dht: Boolean = true,
    val anonymousMode: Boolean = false,
    val extraTrackers: Boolean = true,
    val proxyEnabled: Boolean = false,
    val proxyHost: String = "",
    val proxyPort: Int = 1080,
    val proxyType: Int = 1, // 0 = HTTP, 1 = SOCKS5
)

/**
 * App-wide BitTorrent engine (libtorrent via libtorrent4j).
 *
 * Unlike v1 this lives for the whole process — not a screen — so downloads keep going when
 * the UI is closed (the foreground service keeps the process alive). Resume data is written
 * to disk so every torrent comes back exactly where it was after a restart or crash.
 *
 * Speed work done here:
 *  - High connection limits, fast connect rate, deep request queues, uTP+TCP mixed mode
 *  - UPnP / NAT-PMP port mapping and LSD for more incoming peers
 *  - DHT with several bootstrap routers, announce to every tracker/tier
 *  - ~20 fresh public trackers injected into every torrent ([TrackerManager])
 */
@Singleton
class TorrentEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val trackerManager: TrackerManager,
) {
    companion object {
        private const val TAG = "TorrentEngine"
        private const val DHT_BOOTSTRAP =
            "dht.libtorrent.org:25401,router.bittorrent.com:6881,router.utorrent.com:6881," +
                "dht.transmissionbt.com:6881,router.bitcomet.com:6881,dht.aelitis.com:6881"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sessionManager = SessionManager(false)
    private val handles = ConcurrentHashMap<String, TorrentHandle>()
    private val sequentialWanted = ConcurrentHashMap<String, Boolean>()
    private val errors = ConcurrentHashMap<String, String>()
    private var tickerJob: Job? = null
    private var listenerAdded = false

    @Volatile
    var settings = EngineSettings()
        private set

    private val resumeDir: File get() = File(context.filesDir, "resume").apply { mkdirs() }

    private val _torrents = MutableStateFlow<Map<String, TorrentDownloadInfo>>(emptyMap())
    val torrents: StateFlow<Map<String, TorrentDownloadInfo>> = _torrents.asStateFlow()

    private val _events = MutableSharedFlow<EngineEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<EngineEvent> = _events.asSharedFlow()

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _dhtNodes = MutableStateFlow(0L)
    val dhtNodes: StateFlow<Long> = _dhtNodes.asStateFlow()

    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
    // Lifecycle
    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

    @Synchronized
    fun start(initial: EngineSettings = settings) {
        if (sessionManager.isRunning) return
        settings = initial
        try {
            if (!listenerAdded) {
                sessionManager.addListener(object : AlertListener {
                    override fun types(): IntArray? = null
                    override fun alert(alert: Alert<*>) = handleAlert(alert)
                })
                listenerAdded = true
            }
            val params = SessionParams(buildSettingsPack(initial))
            // POSIX disk I/O is more reliable than mmap on Android (scoped storage, SD cards).
            params.setPosixDiskIO()
            sessionManager.start(params)
            _isRunning.value = true
            startTicker()
            Log.d(TAG, "Engine started")
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to start engine", e)
        }
    }

    fun applySettings(newSettings: EngineSettings) {
        settings = newSettings
        if (!sessionManager.isRunning) return
        runCatching { sessionManager.applySettings(buildSettingsPack(newSettings)) }
            .onFailure { Log.w(TAG, "applySettings failed: ${it.message}") }
    }

    /** Persists resume data for every torrent and stops the session. Blocking; call off the main thread. */
    fun stop() {
        if (!sessionManager.isRunning) return
        saveAllResumeData()
        Thread.sleep(800) // give libtorrent a moment to emit the resume-data alerts
        tickerJob?.cancel()
        sessionManager.stop()
        handles.clear()
        _torrents.value = emptyMap()
        _isRunning.value = false
    }

    private fun buildSettingsPack(s: EngineSettings): SettingsPack {
        val sp = SettingsPack()
        fun int(t: settings_pack.int_types, v: Int) = sp.setInteger(t.swigValue(), v)
        fun bool(t: settings_pack.bool_types, v: Boolean) = sp.setBoolean(t.swigValue(), v)
        fun str(t: settings_pack.string_types, v: String) = sp.setString(t.swigValue(), v)

        // Throughput
        int(settings_pack.int_types.connections_limit, s.maxConnections)
        int(settings_pack.int_types.connection_speed, 200) // new connection attempts per second
        int(settings_pack.int_types.torrent_connect_boost, 30)
        int(settings_pack.int_types.max_out_request_queue, 1500)
        int(settings_pack.int_types.max_allowed_in_request_queue, 2000)
        int(settings_pack.int_types.max_peerlist_size, 4000)
        int(settings_pack.int_types.send_buffer_watermark, 3 * 1024) // KiB
        int(settings_pack.int_types.peer_connect_timeout, 7)
        int(settings_pack.int_types.min_reconnect_time, 30)
        int(settings_pack.int_types.unchoke_slots_limit, 16)
        int(settings_pack.int_types.mixed_mode_algorithm, 0) // prefer TCP when mixing with uTP
        int(settings_pack.int_types.aio_threads, 8)
        int(settings_pack.int_types.hashing_threads, 2)
        bool(settings_pack.bool_types.close_redundant_connections, true)
        bool(settings_pack.bool_types.smooth_connects, false)

        // Queueing
        int(settings_pack.int_types.active_downloads, s.maxActiveDownloads)
        int(settings_pack.int_types.active_seeds, 4)
        int(settings_pack.int_types.active_checking, 2)
        int(settings_pack.int_types.active_limit, s.maxActiveDownloads + 8)

        // Peer discovery
        bool(settings_pack.bool_types.enable_dht, s.dht)
        bool(settings_pack.bool_types.enable_lsd, true)
        bool(settings_pack.bool_types.enable_upnp, true)
        bool(settings_pack.bool_types.enable_natpmp, true)
        bool(settings_pack.bool_types.enable_incoming_utp, true)
        bool(settings_pack.bool_types.announce_to_all_trackers, true)
        bool(settings_pack.bool_types.announce_to_all_tiers, true)
        bool(settings_pack.bool_types.validate_https_trackers, false)
        str(settings_pack.string_types.dht_bootstrap_nodes, DHT_BOOTSTRAP)
        bool(settings_pack.bool_types.anonymous_mode, s.anonymousMode)

        // Limits (bytes/s, 0 = unlimited)
        int(settings_pack.int_types.download_rate_limit, s.downloadLimitKb * 1024)
        int(settings_pack.int_types.upload_rate_limit, s.uploadLimitKb * 1024)

        // Proxy
        if (s.proxyEnabled && s.proxyHost.isNotBlank()) {
            val type = if (s.proxyType == 1) settings_pack.proxy_type_t.socks5 else settings_pack.proxy_type_t.http
            int(settings_pack.int_types.proxy_type, type.swigValue())
            str(settings_pack.string_types.proxy_hostname, s.proxyHost)
            int(settings_pack.int_types.proxy_port, s.proxyPort)
            bool(settings_pack.bool_types.proxy_hostnames, true)
            bool(settings_pack.bool_types.proxy_peer_connections, true)
            bool(settings_pack.bool_types.proxy_tracker_connections, true)
        } else {
            int(settings_pack.int_types.proxy_type, settings_pack.proxy_type_t.none.swigValue())
        }
        return sp
    }

    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
    // Adding torrents
    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

    /** Returns the lowercase info-hash of a magnet, or null if it isn't valid. */
    fun infoHashOf(magnetUri: String): String? = try {
        val ec = error_code()
        val p = libtorrent.parse_magnet_uri(magnetUri, ec)
        if (ec.value() != 0) null else Sha1Hash(p.info_hashes.get_best()).toHex().lowercase()
    } catch (e: Throwable) {
        null
    }

    /** Returns the info-hash of a .torrent file's bytes, or null if invalid. */
    fun infoHashOf(torrentBytes: ByteArray): String? = try {
        TorrentInfo.bdecode(torrentBytes).infoHash().toHex().lowercase()
    } catch (e: Throwable) {
        null
    }

    fun hasResumeData(id: String): Boolean = File(resumeDir, "$id.resume").exists()

    /**
     * Adds a torrent (or restores it from resume data if we have it). Returns the info-hash.
     * [source] is a magnet URI; [torrentBytes] takes priority when provided.
     */
    suspend fun add(
        source: String?,
        torrentBytes: ByteArray?,
        saveDir: File,
        sequential: Boolean,
        startPaused: Boolean = false,
    ): String = withContext(Dispatchers.IO) {
        if (!sessionManager.isRunning) start()
        saveDir.mkdirs()

        val params: AddTorrentParams = when {
            torrentBytes != null -> AddTorrentParams().apply { setTorrentInfo(TorrentInfo.bdecode(torrentBytes)) }
            !source.isNullOrBlank() -> AddTorrentParams.parseMagnetUri(source)
            else -> throw IllegalArgumentException("Nothing to download")
        }
        val id = (params.torrentInfo?.infoHash()?.toHex() ?: params.infoHashes.best.toHex()).lowercase()

        // Already running? Nothing to do.
        handles[id]?.let { if (it.isValid) return@withContext id }

        val restored = loadResumeParams(id)
        val p = restored ?: params
        if (restored != null && restored.torrentInfo == null && params.torrentInfo != null) {
            restored.setTorrentInfo(params.torrentInfo!!)
        }
        if (p.savePath.isNullOrBlank()) p.savePath = saveDir.absolutePath

        if (settings.extraTrackers) {
            p.trackers = (p.trackers + trackerManager.trackers()).distinct()
        }

        var flags: torrent_flags_t = p.flags
        flags = flags.and_(TorrentFlags.PAUSED.inv()).and_(TorrentFlags.AUTO_MANAGED.inv())
        if (startPaused) flags = flags.or_(TorrentFlags.PAUSED)
        flags = if (sequential) flags.or_(TorrentFlags.SEQUENTIAL_DOWNLOAD)
        else flags.and_(TorrentFlags.SEQUENTIAL_DOWNLOAD.inv())
        p.flags = flags
        sequentialWanted[id] = sequential
        errors.remove(id)

        SessionHandle(sessionManager.swig()).asyncAddTorrent(p)
        Log.d(TAG, "Adding $id (restored=${restored != null}, trackers=${p.trackers.size})")
        id
    }

    private fun loadResumeParams(id: String): AddTorrentParams? {
        val file = File(resumeDir, "$id.resume")
        if (!file.exists()) return null
        return try {
            val ec = error_code()
            val atp = libtorrent.read_resume_data_ex(Vectors.bytes2byte_vector(file.readBytes()), ec)
            if (ec.value() != 0) {
                Log.w(TAG, "Bad resume data for $id: ${ec.message()}")
                null
            } else AddTorrentParams(atp)
        } catch (e: Throwable) {
            Log.w(TAG, "Unable to read resume data for $id", e)
            null
        }
    }

    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
    // Controls
    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

    fun pause(id: String) {
        handles[id]?.takeIf { it.isValid }?.let {
            it.unsetFlags(TorrentFlags.AUTO_MANAGED)
            it.pause()
            it.saveResumeData()
        }
    }

    fun resume(id: String) {
        handles[id]?.takeIf { it.isValid }?.let {
            errors.remove(id)
            it.resume()
            it.forceReannounce()
        }
    }

    fun pauseAll() = handles.keys.forEach { pause(it) }
    fun resumeAll() = handles.keys.forEach { resume(it) }

    fun setSequential(id: String, enabled: Boolean) {
        sequentialWanted[id] = enabled
        handles[id]?.takeIf { it.isValid }?.let {
            if (enabled) it.setFlags(TorrentFlags.SEQUENTIAL_DOWNLOAD) else it.unsetFlags(TorrentFlags.SEQUENTIAL_DOWNLOAD)
        }
    }

    /** Re-announces to every tracker and DHT — useful when a download stalls. */
    fun boost(id: String) {
        handles[id]?.takeIf { it.isValid }?.let {
            if (settings.extraTrackers) {
                trackerManager.trackers().forEach { url ->
                    runCatching { it.addTracker(org.libtorrent4j.AnnounceEntry(url)) }
                }
            }
            it.forceReannounce()
            it.forceDHTAnnounce()
        }
    }

    fun remove(id: String, deleteFiles: Boolean) {
        val handle = handles.remove(id)
        if (handle != null && handle.isValid) {
            if (deleteFiles) sessionManager.remove(handle, SessionHandle.DELETE_FILES)
            else sessionManager.remove(handle)
        }
        File(resumeDir, "$id.resume").delete()
        sequentialWanted.remove(id)
        errors.remove(id)
        _torrents.value = _torrents.value - id
    }

    fun saveAllResumeData() {
        handles.values.forEach { h ->
            runCatching { if (h.isValid && h.status().hasMetadata()) h.saveResumeData() }
        }
    }

    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
    // Alerts
    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

    private fun handleAlert(alert: Alert<*>) {
        try {
            when (alert.type()) {
                AlertType.ADD_TORRENT -> {
                    val a = alert as AddTorrentAlert
                    if (a.error().isError) {
                        Log.e(TAG, "Add failed: ${a.error().message}")
                        return
                    }
                    // An alert's handle points into the alert's own memory, which libtorrent frees
                    // after this callback; keeping it caused a native crash (SIGSEGV in is_valid).
                    // Store the session's own copy instead.
                    val hash = a.handle().infoHash()
                    val id = hash.toHex().lowercase()
                    val h = sessionManager.find(hash) ?: return
                    handles[id] = h
                    sequentialWanted[id]?.let { seq ->
                        if (seq) h.setFlags(TorrentFlags.SEQUENTIAL_DOWNLOAD)
                    }
                    _events.tryEmit(EngineEvent.Added(id))
                }
                AlertType.METADATA_RECEIVED -> {
                    val h = (alert as MetadataReceivedAlert).handle()
                    val id = h.infoHash().toHex().lowercase()
                    h.saveResumeData() // persist the metadata so restarts don't need peers again
                    _events.tryEmit(EngineEvent.MetadataReceived(id))
                }
                AlertType.TORRENT_FINISHED -> {
                    val h = (alert as TorrentFinishedAlert).handle()
                    val id = h.infoHash().toHex().lowercase()
                    h.saveResumeData()
                    _events.tryEmit(EngineEvent.Finished(id))
                }
                AlertType.SAVE_RESUME_DATA -> {
                    val a = alert as SaveResumeDataAlert
                    val id = a.handle().infoHash().toHex().lowercase()
                    val bytes = AddTorrentParams.writeResumeDataBuf(a.params())
                    File(resumeDir, "$id.resume").writeBytes(bytes)
                }
                AlertType.TORRENT_ERROR -> {
                    val a = alert as TorrentErrorAlert
                    val id = a.handle().infoHash().toHex().lowercase()
                    val msg = a.error().message ?: "Torrent error"
                    errors[id] = msg
                    _events.tryEmit(EngineEvent.Error(id, msg))
                }
                AlertType.FILE_ERROR -> {
                    val a = alert as FileErrorAlert
                    val id = a.handle().infoHash().toHex().lowercase()
                    val msg = "File error: ${a.error().message}"
                    errors[id] = msg
                    _events.tryEmit(EngineEvent.Error(id, msg))
                }
                else -> Unit
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Alert handling failed for ${alert.type()}: ${e.message}")
        }
    }

    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
    // Status ticker (one loop for all torrents)
    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            var tick = 0L
            while (isActive) {
                delay(1000)
                tick++
                val snapshot = HashMap<String, TorrentDownloadInfo>(handles.size)
                for ((id, h) in handles) {
                    try {
                        if (!h.isValid) continue
                        snapshot[id] = snapshotOf(id, h, h.status())
                    } catch (e: Throwable) {
                        Log.w(TAG, "status failed for $id: ${e.message}")
                    }
                }
                _torrents.value = snapshot
                if (tick % 5 == 0L) _dhtNodes.value = runCatching { sessionManager.dhtNodes() }.getOrDefault(0L)
                // Periodically persist progress so a crash loses at most ~30 s.
                if (tick % 30 == 0L) {
                    handles.values.forEach { h ->
                        runCatching { if (h.isValid && h.needSaveResumeData()) h.saveResumeData() }
                    }
                }
            }
        }
    }

    private fun snapshotOf(id: String, h: TorrentHandle, st: TorrentStatus): TorrentDownloadInfo {
        val ti = if (st.hasMetadata()) h.torrentFile() else null
        val total = ti?.totalSize() ?: st.totalWanted()
        val done = st.totalWantedDone()
        val rate = st.downloadPayloadRate().toLong()
        val paused = st.flags().and_(TorrentFlags.PAUSED).ne(torrent_flags_t())
        val sequential = st.flags().and_(TorrentFlags.SEQUENTIAL_DOWNLOAD).ne(torrent_flags_t())
        val error = errors[id] ?: st.errorCode()?.takeIf { it.isError }?.message

        val state = when {
            error != null -> TorrentDownloadState.ERROR
            st.isFinished && st.isSeeding && !paused -> TorrentDownloadState.SEEDING
            st.isFinished -> TorrentDownloadState.COMPLETED
            paused -> TorrentDownloadState.PAUSED
            !st.hasMetadata() -> TorrentDownloadState.FETCHING_METADATA
            st.state() == TorrentStatus.State.CHECKING_FILES ||
                st.state() == TorrentStatus.State.CHECKING_RESUME_DATA -> TorrentDownloadState.CHECKING
            else -> TorrentDownloadState.DOWNLOADING
        }

        var files: List<String> = emptyList()
        var primary: String? = null
        if (ti != null) {
            val fs = ti.files()
            val n = fs.numFiles()
            val list = ArrayList<String>(minOf(n, 200))
            var maxSize = -1L
            var maxIdx = 0
            for (i in 0 until n) {
                if (fs.padFileAt(i)) continue
                if (list.size < 200) list.add(fs.filePath(i))
                val size = fs.fileSize(i)
                if (size > maxSize) { maxSize = size; maxIdx = i }
            }
            files = list
            primary = File(h.savePath(), fs.filePath(maxIdx)).absolutePath
        }

        return TorrentDownloadInfo(
            id = id,
            name = ti?.name() ?: st.name().ifBlank { id },
            totalSize = total,
            downloadedSize = done,
            downloadSpeed = rate,
            uploadSpeed = st.uploadPayloadRate().toLong(),
            seeds = st.numSeeds(),
            peers = st.numPeers(),
            connections = st.numConnections(),
            progress = if (total > 0) (done.toDouble() / total).toFloat().coerceIn(0f, 1f) else st.progress(),
            savePath = h.savePath(),
            state = state,
            eta = if (rate > 0 && total > done) (total - done) / rate else 0L,
            sequential = sequential,
            hasMetadata = st.hasMetadata(),
            files = files,
            primaryFile = primary,
            error = error,
        )
    }
}
