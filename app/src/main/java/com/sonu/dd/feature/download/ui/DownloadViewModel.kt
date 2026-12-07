package com.sonu.dd.feature.download.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonu.dd.core.domain.model.DownloadState
import com.sonu.dd.core.domain.model.TorrentSource
import com.sonu.dd.core.download.DownloadManager
import com.sonu.dd.core.download.TransferStats
import com.sonu.dd.core.util.userMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Thin UI adapter over [DownloadManager]. Downloads are owned by the app-wide manager,
 * so they keep running no matter which screen is open (or if none is).
 */
@HiltViewModel
class DownloadViewModel @Inject constructor(
    private val manager: DownloadManager,
) : ViewModel() {

    val downloads: StateFlow<List<DownloadState>> = manager.downloads
    val stats: StateFlow<TransferStats> = manager.stats
    val networkAllowed: StateFlow<Boolean> = manager.networkAllowed
    val speedHistory: StateFlow<List<Long>> = manager.speedHistory

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    init {
        viewModelScope.launch { manager.messages.collect { _messages.send(it) } }
    }

    fun addLink(link: String, name: String = "") {
        viewModelScope.launch {
            val trimmed = link.trim()
            val displayName = name.ifBlank {
                Regex("[?&]dn=([^&]+)").find(trimmed)?.groupValues?.get(1)
                    ?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrNull() }
                    ?: "Torrent"
            }
            manager.add(trimmed, displayName, 0, TorrentSource.KNABEN)
                .onSuccess { _messages.send("Added: $displayName") }
                .onFailure { _messages.send("Couldn't add: ${it.userMessage()}") }
        }
    }

    fun addTorrentFile(uri: Uri) {
        viewModelScope.launch {
            manager.addTorrentFile(uri)
                .onSuccess { _messages.send("Torrent added") }
                .onFailure { _messages.send("Couldn't open torrent: ${it.userMessage()}") }
        }
    }

    fun pause(id: String) = manager.pause(id)
    fun resume(id: String) = manager.resume(id)
    fun remove(id: String, deleteFiles: Boolean) = manager.remove(id, deleteFiles)
    fun setSequential(id: String, enabled: Boolean) = manager.setSequential(id, enabled)
    fun boost(id: String) {
        manager.boost(id)
        viewModelScope.launch { _messages.send("Asked every tracker and the DHT for more peers") }
    }
    fun pauseAll() = manager.pauseAll()
    fun resumeAll() = manager.resumeAll()
    fun clearFinished() = manager.clearFinished()
}
