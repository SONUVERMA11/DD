package com.sonu.dd.core.download

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.sonu.dd.DDApplication
import com.sonu.dd.MainActivity
import com.sonu.dd.R
import com.sonu.dd.core.data.datastore.DDPreferences
import com.sonu.dd.core.data.db.DownloadDao
import com.sonu.dd.core.data.db.DownloadEntity
import com.sonu.dd.core.data.db.LibraryDao
import com.sonu.dd.core.data.db.LibraryItemEntity
import com.sonu.dd.core.domain.model.DownloadState
import com.sonu.dd.core.domain.model.DownloadStatus
import com.sonu.dd.core.domain.model.FileCategory
import com.sonu.dd.core.domain.model.TorrentSource
import com.sonu.dd.core.network.NetworkConfig
import com.sonu.dd.core.torrent.EngineEvent
import com.sonu.dd.core.torrent.EngineSettings
import com.sonu.dd.core.torrent.TorrentDownloadInfo
import com.sonu.dd.core.torrent.TorrentDownloadState
import com.sonu.dd.core.torrent.TorrentEngine
import com.sonu.dd.core.torrent.TrackerManager
import com.sonu.dd.core.util.FileUtils
import com.sonu.dd.core.util.userMessage
import com.sonu.dd.feature.search.data.await
import com.sonu.dd.service.DownloadForegroundService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

data class TransferStats(
    val downloadSpeed: Long = 0,
    val uploadSpeed: Long = 0,
    val peakSpeed: Long = 0,
    val activeCount: Int = 0,
    val dhtNodes: Long = 0,
)

/**
 * Single owner of all downloads for the whole app process.
 *
 * - Restores unfinished downloads (with resume data) on launch
 * - Merges the database rows with live engine state into [downloads]
 * - Handles completion: library entry, media scan, notification
 * - Keeps the foreground service running while anything is active
 * - Applies speed / network / proxy preferences live
 */
@Singleton
class DownloadManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val engine: TorrentEngine,
    private val trackerManager: TrackerManager,
    private val downloadDao: DownloadDao,
    private val libraryDao: LibraryDao,
    private val preferences: DDPreferences,
    private val httpClient: OkHttpClient,
) {
    companion object {
        private const val TAG = "DownloadManager"
        private const val HISTORY_POINTS = 60
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val initialized = AtomicBoolean(false)
    private val completedHandled = java.util.Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())

    /** Last (progress bucket, status) written per torrent, so the DB isn't rewritten when nothing changed. */
    private val persisted = ConcurrentHashMap<String, Pair<Int, String>>()

    private val _peak = MutableStateFlow(0L)
    private val _networkAllowed = MutableStateFlow(true)
    val networkAllowed: StateFlow<Boolean> = _networkAllowed.asStateFlow()

    /** Human-readable one-off notices (e.g. a resume that failed). */
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    /** Total download speed for the last [HISTORY_POINTS] seconds, oldest first. */
    private val _speedHistory = MutableStateFlow<List<Long>>(emptyList())
    val speedHistory: StateFlow<List<Long>> = _speedHistory.asStateFlow()

    /** Every download, newest first, with live progress merged in. */
    val downloads: StateFlow<List<DownloadState>> = combine(
        downloadDao.getAllDownloads(),
        engine.torrents,
    ) { rows, live -> rows.map { it.toState(live[it.id]) } }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val stats: StateFlow<TransferStats> = combine(engine.torrents, _peak, engine.dhtNodes) { live, peak, dht ->
        val down = live.values.sumOf { it.downloadSpeed }
        val up = live.values.sumOf { it.uploadSpeed }
        if (down > peak) _peak.value = down
        TransferStats(
            downloadSpeed = down,
            uploadSpeed = up,
            peakSpeed = maxOf(peak, down),
            activeCount = live.values.count {
                it.state == TorrentDownloadState.DOWNLOADING || it.state == TorrentDownloadState.FETCHING_METADATA ||
                    it.state == TorrentDownloadState.CHECKING
            },
            dhtNodes = dht,
        )
    }.stateIn(scope, SharingStarted.Eagerly, TransferStats())

    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
    // Startup
    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

    fun initialize() {
        if (!initialized.compareAndSet(false, true)) return
        scope.launch {
            engine.start(readEngineSettings())
            launch { trackerManager.refreshIfStale() }
            restoreUnfinished()
        }
        observePreferences()
        observeEngineEvents()
        observeNetwork()
        observeForegroundNeed()
    }

    private suspend fun readEngineSettings() = EngineSettings(
        downloadLimitKb = preferences.downloadLimitKbFlow.first(),
        uploadLimitKb = preferences.uploadLimitKbFlow.first(),
        maxConnections = preferences.maxConnectionsFlow.first(),
        maxActiveDownloads = preferences.simultaneousDownloadsFlow.first().coerceIn(1, 8),
        dht = preferences.dhtEnabledFlow.first(),
        anonymousMode = preferences.anonymousModeFlow.first(),
        extraTrackers = preferences.extraTrackersFlow.first(),
        proxyEnabled = preferences.proxyEnabledFlow.first(),
        proxyHost = preferences.proxyHostFlow.first(),
        proxyPort = preferences.proxyPortFlow.first(),
        proxyType = preferences.proxyTypeFlow.first(),
    )

    private suspend fun restoreUnfinished() {
        val rows = downloadDao.getUnfinishedDownloads()
        val autoResume = preferences.autoResumeFlow.first()
        for (row in rows) {
            try {
                engine.add(
                    source = row.magnetUri.takeIf { it.startsWith("magnet:") },
                    torrentBytes = torrentCacheFile(row.id).takeIf { it.exists() }?.readBytes(),
                    saveDir = File(row.savePath.ifBlank { defaultSaveDir().absolutePath }),
                    sequential = row.sequential,
                    startPaused = row.userPaused || !autoResume,
                )
            } catch (e: Exception) {
                Log.w(TAG, "Could not restore ${row.name}: ${e.message}")
                downloadDao.updateStatus(row.id, DownloadStatus.FAILED.name)
            }
        }
        Log.d(TAG, "Restored ${rows.size} downloads")
    }

    private fun observePreferences() {
        scope.launch {
            combine(
                preferences.downloadLimitKbFlow, preferences.uploadLimitKbFlow, preferences.maxConnectionsFlow,
                preferences.simultaneousDownloadsFlow, preferences.dhtEnabledFlow,
            ) { d, u, c, sim, dht -> listOf<Any>(d, u, c, sim, dht) }
                .combine(
                    combine(
                        preferences.anonymousModeFlow, preferences.extraTrackersFlow, preferences.proxyEnabledFlow,
                        preferences.proxyHostFlow, preferences.proxyPortFlow,
                    ) { a, t, pe, ph, pp -> listOf<Any>(a, t, pe, ph, pp) },
                ) { a, b -> a + b }
                .combine(preferences.proxyTypeFlow) { list, pt -> list + pt }
                .distinctUntilChanged()
                .collect { v ->
                    val s = EngineSettings(
                        downloadLimitKb = v[0] as Int, uploadLimitKb = v[1] as Int, maxConnections = v[2] as Int,
                        maxActiveDownloads = (v[3] as Int).coerceIn(1, 8), dht = v[4] as Boolean,
                        anonymousMode = v[5] as Boolean, extraTrackers = v[6] as Boolean,
                        proxyEnabled = v[7] as Boolean, proxyHost = v[8] as String, proxyPort = v[9] as Int,
                        proxyType = v[10] as Int,
                    )
                    NetworkConfig.proxyEnabled = s.proxyEnabled
                    NetworkConfig.proxyHost = s.proxyHost
                    NetworkConfig.proxyPort = s.proxyPort
                    NetworkConfig.proxyType = s.proxyType
                    engine.applySettings(s)
                }
        }
        scope.launch { preferences.secureDnsFlow.collect { NetworkConfig.secureDns = it } }
    }

    private fun observeEngineEvents() {
        scope.launch {
            engine.events.collect { event ->
                when (event) {
                    is EngineEvent.Finished -> onFinished(event.id)
                    is EngineEvent.MetadataReceived -> {
                        engine.torrents.value[event.id]?.let { downloadDao.updateMeta(it.id, it.name, it.totalSize) }
                    }
                    is EngineEvent.Error -> {
                        if (preferences.failedAlertFlow.first()) notify(event.id.hashCode(), "Download problem", event.message)
                    }
                    is EngineEvent.Added -> Unit
                }
            }
        }
        // Speed history for the graph (1 Hz) and cheap, deduplicated progress persistence.
        scope.launch {
            var lastPersist = 0L
            engine.torrents.collect { live ->
                val total = live.values.sumOf { it.downloadSpeed }
                _speedHistory.value = (_speedHistory.value + total).takeLast(HISTORY_POINTS)

                val now = System.currentTimeMillis()
                if (now - lastPersist < 3000) return@collect
                lastPersist = now
                live.values.forEach { info -> persistIfChanged(info) }
            }
        }
    }

    private suspend fun persistIfChanged(info: TorrentDownloadInfo) {
        val done = info.hasMetadata && info.progress >= 1f
        val status = (if (done) DownloadStatus.COMPLETED else info.state.toStatus()).name
        val bucket = (info.progress * 1000).toInt()
        val key = bucket to status
        if (persisted[info.id] != key) {
            persisted[info.id] = key
            downloadDao.updateProgress(info.id, info.progress, info.downloadedSize)
            downloadDao.updateStatus(info.id, status)
            if (info.hasMetadata) downloadDao.updateMeta(info.id, info.name, info.totalSize)
        }
        if (done || info.state == TorrentDownloadState.COMPLETED || info.state == TorrentDownloadState.SEEDING) {
            onFinished(info.id)
        }
    }

    /** Pauses everything on metered networks when "Wi-Fi only" is on. */
    private fun observeNetwork() {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return
        fun evaluate() {
            scope.launch {
                val wifiOnly = preferences.wifiOnlyFlow.first()
                val caps = cm.getNetworkCapabilities(cm.activeNetwork)
                val unmetered = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == true
                val allowed = !wifiOnly || unmetered
                if (allowed != _networkAllowed.value) {
                    _networkAllowed.value = allowed
                    if (allowed) resumeAll(onlyAuto = true) else engine.pauseAll()
                }
            }
        }
        runCatching {
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = evaluate()
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = evaluate()
                override fun onLost(network: Network) = evaluate()
            })
        }
        scope.launch { preferences.wifiOnlyFlow.collect { evaluate() } }
    }

    private fun observeForegroundNeed() {
        scope.launch {
            engine.torrents
                .map { live -> live.values.any { it.state.needsForeground() } }
                .distinctUntilChanged()
                .collect { needed ->
                    val intent = Intent(context, DownloadForegroundService::class.java)
                    if (needed) {
                        intent.action = DownloadForegroundService.ACTION_START
                        runCatching { ContextCompat.startForegroundService(context, intent) }
                            .onFailure { Log.w(TAG, "Cannot start foreground service: ${it.message}") }
                    } else {
                        intent.action = DownloadForegroundService.ACTION_STOP
                        runCatching { context.startService(intent) }
                        engine.saveAllResumeData()
                    }
                }
        }
    }

    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
    // Public API
    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

    /**
     * Starts a download from a magnet URI, an http(s) link to a .torrent file, or a web page
     * that contains a magnet link. Returns the download id (info-hash).
     */
    suspend fun add(
        link: String,
        name: String,
        size: Long = 0,
        source: TorrentSource = TorrentSource.KNABEN,
        sequential: Boolean? = null,
    ): Result<String> = runCatching {
        initialize()
        val seq = sequential ?: preferences.sequentialDefaultFlow.first()
        var magnet: String? = null
        var bytes: ByteArray? = null
        val trimmed = link.trim()
        when {
            trimmed.startsWith("magnet:", true) -> magnet = trimmed
            trimmed.matches(Regex("(?i)[0-9a-f]{40}")) -> magnet = "magnet:?xt=urn:btih:${trimmed.lowercase()}"
            trimmed.startsWith("http", true) -> {
                when (val fetched = fetchTorrent(trimmed)) {
                    is Fetched.Magnet -> magnet = fetched.uri
                    is Fetched.Bytes -> bytes = fetched.data
                }
            }
            else -> throw IllegalArgumentException("That isn't a magnet link, info-hash or .torrent URL")
        }
        addInternal(magnet, bytes, name, size, source, seq)
    }

    /** Adds a .torrent file the user opened or picked. */
    suspend fun addTorrentFile(uri: Uri): Result<String> = runCatching {
        initialize()
        val bytes = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        } ?: throw IllegalArgumentException("Couldn't read that file")
        addInternal(null, bytes, uri.lastPathSegment ?: "Torrent", 0, TorrentSource.KNABEN, preferences.sequentialDefaultFlow.first())
    }

    private suspend fun addInternal(
        magnet: String?, bytes: ByteArray?, name: String, size: Long, source: TorrentSource, sequential: Boolean,
    ): String {
        val id = (if (bytes != null) engine.infoHashOf(bytes) else magnet?.let { engine.infoHashOf(it) })
            ?: throw IllegalArgumentException(
                if (bytes != null) "The link didn't return a torrent file (the site may need a browser). Try another result."
                else "That magnet link is invalid",
            )
        if (bytes != null) torrentCacheFile(id).apply { parentFile?.mkdirs() }.writeBytes(bytes)

        val existing = downloadDao.getDownloadById(id)
        val saveDir = existing?.savePath?.takeIf { it.isNotBlank() }?.let(::File) ?: defaultSaveDir()
        if (existing == null || existing.status == DownloadStatus.FAILED.name) {
            downloadDao.insertDownload(
                DownloadEntity(
                    id = id, name = name.ifBlank { id }, magnetUri = magnet.orEmpty(),
                    totalSize = size, downloadedSize = 0, progress = 0f,
                    status = DownloadStatus.METADATA.name, source = source.name, filePath = "",
                    selectedFormat = "original", addedTimestamp = System.currentTimeMillis(),
                    savePath = saveDir.absolutePath, sequential = sequential,
                )
            )
        }
        completedHandled.remove(id)
        persisted.remove(id)
        engine.add(magnet, bytes, saveDir, sequential, startPaused = !_networkAllowed.value)
        return id
    }

    fun pause(id: String) {
        engine.pause(id)
        scope.launch {
            downloadDao.setUserPaused(id, true)
            downloadDao.updateStatus(id, DownloadStatus.PAUSED.name)
        }
    }

    fun resume(id: String) {
        scope.launch {
            downloadDao.setUserPaused(id, false)
            if (engine.torrents.value.containsKey(id)) {
                engine.resume(id)
            } else {
                // Not in the session (e.g. failed earlier) — re-add it.
                val row = downloadDao.getDownloadById(id) ?: return@launch
                runCatching {
                    engine.add(
                        row.magnetUri.takeIf { it.isNotBlank() },
                        torrentCacheFile(id).takeIf { it.exists() }?.readBytes(),
                        File(row.savePath.ifBlank { defaultSaveDir().absolutePath }),
                        row.sequential,
                    )
                }.onSuccess {
                    persisted.remove(id)
                    downloadDao.updateStatus(id, DownloadStatus.METADATA.name)
                }.onFailure {
                    _messages.tryEmit("Couldn't resume ${row.name}: ${it.userMessage()}")
                }
            }
        }
    }

    fun pauseAll() = downloads.value.filter { it.status.isActive }.forEach { pause(it.id) }

    fun resumeAll(onlyAuto: Boolean = false) {
        scope.launch {
            downloads.value.filter { it.status == DownloadStatus.PAUSED || it.status == DownloadStatus.FAILED }.forEach { d ->
                val row = downloadDao.getDownloadById(d.id)
                if (!onlyAuto || row?.userPaused != true) resume(d.id)
            }
        }
    }

    fun remove(id: String, deleteFiles: Boolean) {
        engine.remove(id, deleteFiles)
        persisted.remove(id)
        scope.launch {
            downloadDao.deleteDownload(id)
            torrentCacheFile(id).delete()
            if (deleteFiles) libraryDao.deleteById(id)
        }
    }

    fun setSequential(id: String, enabled: Boolean) {
        engine.setSequential(id, enabled)
        scope.launch { downloadDao.setSequential(id, enabled) }
    }

    fun boost(id: String) = engine.boost(id)

    fun clearFinished() {
        scope.launch {
            downloads.value.filter { it.status == DownloadStatus.COMPLETED || it.status == DownloadStatus.FAILED }
                .forEach { d ->
                    engine.remove(d.id, deleteFiles = false)
                    persisted.remove(d.id)
                    downloadDao.deleteDownload(d.id)
                }
        }
    }

    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
    // Completion
    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

    private suspend fun onFinished(id: String) {
        if (!completedHandled.add(id)) return
        val info = engine.torrents.value[id]
        val row = downloadDao.getDownloadById(id)
        if (row?.completedTimestamp != null && row.status == DownloadStatus.COMPLETED.name) return

        val primary = info?.primaryFile ?: File(info?.savePath ?: defaultSaveDir().absolutePath, info?.name ?: id).absolutePath
        val file = File(primary)
        val name = info?.name ?: row?.name ?: file.name
        val size = info?.totalSize?.takeIf { it > 0 } ?: file.length()

        downloadDao.markCompleted(id, primary, System.currentTimeMillis())
        downloadDao.updateProgress(id, 1f, size)
        downloadDao.updateStatus(id, DownloadStatus.COMPLETED.name)

        val ext = file.extension.lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: FileUtils.getMimeType(file.name)
        libraryDao.insertItem(
            LibraryItemEntity(
                id = id, name = name, filePath = primary, size = size, mimeType = mime,
                category = FileCategory.fromMimeType(mime).name, format = ext.uppercase().ifBlank { "FILE" },
                downloadedAt = System.currentTimeMillis(), thumbnailPath = null,
            )
        )

        // Make every downloaded file visible in Gallery / Files / Music apps.
        if (preferences.autoSaveGalleryFlow.first()) {
            val root = File(info?.savePath ?: file.parent.orEmpty())
            val paths = info?.files?.map { File(root, it).absolutePath }?.takeIf { it.isNotEmpty() } ?: listOf(primary)
            MediaScannerConnection.scanFile(context, paths.toTypedArray(), null, null)
        }

        if (!preferences.seedAfterDoneFlow.first()) {
            engine.pause(id)
        }
        notify(id.hashCode(), "Download complete", name)
        Log.d(TAG, "Completed $name → $primary")
    }

    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
    // Helpers
    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

    private sealed interface Fetched {
        data class Magnet(val uri: String) : Fetched
        class Bytes(val data: ByteArray) : Fetched
    }

    /**
     * Downloads a .torrent over HTTP. Follows redirects manually so magnet: redirects (Jackett)
     * work, and if the URL turns out to be a web page it looks for a magnet link inside it,
     * which is what many index "download" links really are.
     */
    private suspend fun fetchTorrent(url: String): Fetched {
        val client = httpClient.newBuilder().followRedirects(false).followSslRedirects(false).build()
        var current = url
        repeat(6) {
            val response = client.newCall(
                Request.Builder().url(current)
                    .header("Accept", "application/x-bittorrent, text/html;q=0.8, */*;q=0.5")
                    .build(),
            ).await()
            response.use { resp ->
                if (resp.isRedirect) {
                    val location = resp.header("Location") ?: throw IllegalStateException("The site sent a broken redirect")
                    if (location.startsWith("magnet:", true)) return Fetched.Magnet(location)
                    current = resp.request.url.resolve(location)?.toString() ?: location
                } else {
                    if (!resp.isSuccessful) throw com.sonu.dd.feature.search.data.HttpStatusException(resp.code, current)
                    val body = resp.body?.bytes() ?: throw IllegalStateException("The site returned an empty file")
                    if (body.isEmpty()) throw IllegalStateException("The site returned an empty file")
                    val head = String(body, 0, minOf(body.size, 64), Charsets.ISO_8859_1).trimStart()
                    if (head.startsWith("magnet:", true)) return Fetched.Magnet(String(body).trim())
                    // Bencoded torrents start with "d" (a dictionary). Anything else is probably HTML.
                    if (head.startsWith("d") && engine.infoHashOf(body) != null) return Fetched.Bytes(body)
                    val contentType = resp.header("Content-Type").orEmpty()
                    if (contentType.contains("html", true) || head.startsWith("<")) {
                        val html = String(body, Charsets.UTF_8)
                        val magnet = Jsoup.parse(html, current).selectFirst("a[href^=magnet:]")?.attr("href")
                            ?: Regex("magnet:\\?xt=urn:btih:[^\"'<\\s]+").find(html)?.value?.replace("&amp;", "&")
                        if (magnet != null) return Fetched.Magnet(magnet)
                        throw IllegalStateException("That page has no magnet link or torrent file. Try another result.")
                    }
                    return Fetched.Bytes(body)
                }
            }
        }
        throw IllegalStateException("Too many redirects")
    }

    private fun torrentCacheFile(id: String) = File(context.filesDir, "torrents/$id.torrent")

    fun defaultSaveDir(): File {
        val publicDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "DD")
        if ((publicDir.exists() || publicDir.mkdirs()) && publicDir.canWrite()) return publicDir
        // Fallback: app-specific external storage (always writable, no permission needed)
        val appDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "DD")
        appDir.mkdirs()
        return appDir
    }

    private fun notify(id: Int, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN_DOWNLOADS, true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, DDApplication.CHANNEL_COMPLETION)
            .setSmallIcon(R.drawable.ic_stat_dd)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id, n) }
    }

    private fun TorrentDownloadState.needsForeground() =
        this == TorrentDownloadState.DOWNLOADING || this == TorrentDownloadState.FETCHING_METADATA ||
            this == TorrentDownloadState.CHECKING || this == TorrentDownloadState.SEEDING

    private fun TorrentDownloadState.toStatus() = when (this) {
        TorrentDownloadState.FETCHING_METADATA -> DownloadStatus.METADATA
        TorrentDownloadState.CHECKING -> DownloadStatus.CHECKING
        TorrentDownloadState.DOWNLOADING -> DownloadStatus.DOWNLOADING
        TorrentDownloadState.PAUSED -> DownloadStatus.PAUSED
        TorrentDownloadState.COMPLETED -> DownloadStatus.COMPLETED
        TorrentDownloadState.SEEDING -> DownloadStatus.SEEDING
        TorrentDownloadState.ERROR -> DownloadStatus.FAILED
    }

    private fun DownloadEntity.toState(live: TorrentDownloadInfo?): DownloadState {
        val status = when {
            live != null -> {
                val s = live.state.toStatus()
                // A finished-then-paused torrent is "completed", not "paused".
                if (s == DownloadStatus.PAUSED && (completedTimestamp != null || live.progress >= 1f)) DownloadStatus.COMPLETED else s
            }
            else -> DownloadStatus.parse(status)
        }
        return DownloadState(
            id = id,
            name = live?.name?.takeIf { live.hasMetadata } ?: name,
            magnetUri = magnetUri,
            totalSize = live?.totalSize?.takeIf { it > 0 } ?: totalSize,
            downloadedSize = live?.downloadedSize ?: downloadedSize,
            progress = live?.progress ?: progress,
            downloadSpeed = live?.downloadSpeed ?: 0,
            uploadSpeed = live?.uploadSpeed ?: 0,
            seeds = live?.seeds ?: 0,
            peers = live?.peers ?: 0,
            eta = live?.eta ?: 0,
            status = status,
            source = TorrentSource.parse(source),
            filePath = filePath.ifBlank { live?.primaryFile.orEmpty() },
            selectedFormat = selectedFormat,
            addedTimestamp = addedTimestamp,
            sequential = live?.sequential ?: sequential,
            connections = live?.connections ?: 0,
            error = live?.error,
            files = live?.files.orEmpty(),
        )
    }
}
