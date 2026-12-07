package com.sonu.dd.core.torrent

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps a fresh list of the fastest public trackers. Adding them to every torrent is the
 * single biggest win for "time to first byte" and peer count, especially for magnets that
 * come with few or dead trackers.
 *
 * Source: the free, daily-updated ngosang/trackerslist (GitHub). A bundled list is used
 * until the first refresh and whenever the network fetch fails.
 */
@Singleton
class TrackerManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val client: OkHttpClient,
) {
    companion object {
        private const val TAG = "TrackerManager"
        private const val REFRESH_MS = 24 * 60 * 60 * 1000L
        private val SOURCES = listOf(
            "https://ngosang.github.io/trackerslist/trackers_best.txt",
            "https://raw.githubusercontent.com/ngosang/trackerslist/master/trackers_best.txt",
            "https://cdn.jsdelivr.net/gh/ngosang/trackerslist@master/trackers_best.txt",
        )

        val BUNDLED = listOf(
            "udp://tracker.opentrackr.org:1337/announce",
            "udp://open.demonii.com:1337/announce",
            "udp://open.stealth.si:80/announce",
            "udp://tracker.torrent.eu.org:451/announce",
            "udp://exodus.desync.com:6969/announce",
            "udp://explodie.org:6969/announce",
            "udp://tracker.qu.ax:6969/announce",
            "udp://tracker.ololosh.space:6969/announce",
            "udp://tracker.dler.org:6969/announce",
            "udp://tracker.tiny-vps.com:6969/announce",
            "udp://tracker.theoks.net:6969/announce",
            "udp://tracker-udp.gbitt.info:80/announce",
            "udp://opentracker.io:6969/announce",
            "udp://open.tracker.cl:1337/announce",
            "udp://tracker.bittor.pw:1337/announce",
            "udp://retracker01-msk-virt.corbina.net:80/announce",
            "https://tracker.tamersunion.org:443/announce",
            "https://tracker.gbitt.info:443/announce",
            "http://tracker.opentrackr.org:1337/announce",
            "http://open.tracker.cl:1337/announce",
        )
    }

    private val cacheFile get() = File(context.filesDir, "trackers_best.txt")

    @Volatile
    private var cached: List<String>? = null

    /** Returns the best trackers available right now without blocking on the network. */
    fun trackers(): List<String> {
        cached?.let { return it }
        val fromDisk = runCatching {
            cacheFile.takeIf { it.exists() }?.readLines()?.map { it.trim() }?.filter { it.contains("://") }
        }.getOrNull()
        val list = if (fromDisk.isNullOrEmpty()) BUNDLED else (fromDisk + BUNDLED).distinct()
        cached = list
        return list
    }

    /** Refreshes from the network at most once a day. Safe to call often. */
    suspend fun refreshIfStale() = withContext(Dispatchers.IO) {
        val file = cacheFile
        if (file.exists() && System.currentTimeMillis() - file.lastModified() < REFRESH_MS) return@withContext
        for (url in SOURCES) {
            try {
                client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val lines = resp.body?.string().orEmpty().lines().map { it.trim() }.filter { it.contains("://") }
                    if (lines.size >= 5) {
                        file.writeText(lines.joinToString("\n"))
                        cached = (lines + BUNDLED).distinct()
                        Log.d(TAG, "Refreshed ${lines.size} trackers from $url")
                        return@withContext
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Tracker refresh failed from $url: ${e.message}")
            }
        }
    }
}
