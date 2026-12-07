package com.sonu.dd.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.sonu.dd.DDApplication
import com.sonu.dd.MainActivity
import com.sonu.dd.core.download.DownloadManager
import com.sonu.dd.core.download.TransferStats
import com.sonu.dd.core.util.FileUtils
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Keeps the process (and therefore the torrent engine) alive while downloads run,
 * with a live speed / progress notification and Pause / Resume actions.
 */
@AndroidEntryPoint
class DownloadForegroundService : Service() {

    @Inject lateinit var downloadManager: DownloadManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observeJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var inForeground = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopEverything()
                return START_NOT_STICKY
            }
            ACTION_PAUSE_ALL -> downloadManager.pauseAll()
            ACTION_RESUME_ALL -> downloadManager.resumeAll()
        }
        goForeground(buildNotification(downloadManager.stats.value, 0f, 0))
        observe()
        return START_STICKY
    }

    private fun goForeground(notification: Notification) {
        if (inForeground) return
        val type = when {
            Build.VERSION.SDK_INT >= 34 -> ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            Build.VERSION.SDK_INT >= 29 -> ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            else -> 0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
        inForeground = true
        acquireWakeLock()
    }

    @OptIn(kotlinx.coroutines.FlowPreview::class)
    private fun observe() {
        if (observeJob != null) return
        observeJob = scope.launch {
            combine(downloadManager.stats, downloadManager.downloads) { stats, list ->
                val active = list.filter { it.status.isActive }
                val total = active.sumOf { it.totalSize }
                val done = active.sumOf { it.downloadedSize }
                Triple(stats, if (total > 0) done.toFloat() / total else 0f, active.size)
            }.sample(1500).collect { (stats, progress, count) ->
                val manager = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
                manager.notify(NOTIFICATION_ID, buildNotification(stats, progress, count))
            }
        }
    }

    private fun buildNotification(stats: TransferStats, progress: Float, count: Int): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN_DOWNLOADS, true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        fun action(code: Int, act: String) = PendingIntent.getService(
            this, code, Intent(this, DownloadForegroundService::class.java).setAction(act),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val title = if (count > 0) "Downloading $count item${if (count == 1) "" else "s"}" else "DD is ready"
        val text = "↓ ${FileUtils.formatSpeed(stats.downloadSpeed)}   ↑ ${FileUtils.formatSpeed(stats.uploadSpeed)}"
        return NotificationCompat.Builder(this, DDApplication.CHANNEL_DOWNLOADS)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setProgress(100, (progress * 100).toInt(), count > 0 && progress <= 0f)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_media_pause, "Pause all", action(1, ACTION_PAUSE_ALL))
            .addAction(android.R.drawable.ic_media_play, "Resume all", action(2, ACTION_RESUME_ALL))
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "DD:downloads").apply {
            setReferenceCounted(false)
            acquire(6 * 60 * 60 * 1000L) // safety cap; released as soon as downloads stop
        }
    }

    private fun stopEverything() {
        observeJob?.cancel()
        observeJob = null
        wakeLock?.takeIf { it.isHeld }?.release()
        inForeground = false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        wakeLock?.takeIf { it.isHeld }?.release()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.sonu.dd.START"
        const val ACTION_STOP = "com.sonu.dd.STOP"
        const val ACTION_PAUSE_ALL = "com.sonu.dd.PAUSE_ALL"
        const val ACTION_RESUME_ALL = "com.sonu.dd.RESUME_ALL"
    }
}
