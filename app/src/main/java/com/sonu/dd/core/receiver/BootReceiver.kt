package com.sonu.dd.core.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.sonu.dd.core.download.DownloadManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Restarts unfinished downloads after a reboot (respecting "Auto-resume").
 * [DownloadManager.initialize] restores every unfinished torrent from its resume data.
 */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {
    @Inject lateinit var downloadManager: DownloadManager

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            downloadManager.initialize()
        }
    }
}
