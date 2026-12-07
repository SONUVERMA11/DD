package com.sonu.dd.feature.settings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonu.dd.core.data.datastore.DDPreferences
import com.sonu.dd.core.data.db.SearchCacheDao
import com.sonu.dd.core.data.db.SearchHistoryDao
import com.sonu.dd.core.domain.model.TorrentSource
import com.sonu.dd.core.ui.theme.DDTheme
import com.sonu.dd.feature.search.data.TorznabEndpoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    // Appearance
    val theme: DDTheme = DDTheme.MIDNIGHT_DARK,
    val followSystem: Boolean = false,
    val animationLevel: Int = 0,
    // Downloads
    val autoSaveGallery: Boolean = true,
    val simultaneousDownloads: Int = 3,
    val autoResume: Boolean = true,
    val sequentialDefault: Boolean = false,
    val seedAfterDone: Boolean = false,
    val wifiOnly: Boolean = false,
    // Speed
    val downloadLimitKb: Int = 0,
    val uploadLimitKb: Int = 0,
    val maxConnections: Int = 500,
    val extraTrackers: Boolean = true,
    val dhtEnabled: Boolean = true,
    // Search
    val disabledSources: Set<String> = emptySet(),
    val torznab: List<TorznabEndpoint> = emptyList(),
    val searchTimeoutSec: Int = 12,
    // Network & privacy
    val secureDns: Boolean = true,
    val proxyEnabled: Boolean = false,
    val proxyHost: String = "",
    val proxyPort: Int = 1080,
    val proxyType: Int = 1, // 0 = HTTP, 1 = SOCKS5
    val anonymousMode: Boolean = false,
    val incognito: Boolean = false,
    val failedAlert: Boolean = true,
) {
    fun isSourceEnabled(s: TorrentSource) = s.name !in disabledSources
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefs: DDPreferences,
    private val searchHistoryDao: SearchHistoryDao,
    private val searchCacheDao: SearchCacheDao,
) : ViewModel() {

    // Order matters: indexes below match this list.
    private val flows: List<Flow<Any?>> = listOf(
        prefs.themeFlow, prefs.followSystemThemeFlow, prefs.animationLevelFlow,                // 0-2
        prefs.autoSaveGalleryFlow, prefs.simultaneousDownloadsFlow, prefs.autoResumeFlow,     // 3-5
        prefs.sequentialDefaultFlow, prefs.seedAfterDoneFlow, prefs.wifiOnlyFlow,             // 6-8
        prefs.downloadLimitKbFlow, prefs.uploadLimitKbFlow, prefs.maxConnectionsFlow,         // 9-11
        prefs.extraTrackersFlow, prefs.dhtEnabledFlow,                                        // 12-13
        prefs.disabledSourcesFlow, prefs.torznabEndpointsFlow, prefs.searchTimeoutSecFlow,    // 14-16
        prefs.secureDnsFlow, prefs.proxyEnabledFlow, prefs.proxyHostFlow,                     // 17-19
        prefs.proxyPortFlow, prefs.proxyTypeFlow, prefs.anonymousModeFlow,                    // 20-22
        prefs.incognitoDownloadsFlow, prefs.failedAlertFlow,                                  // 23-24
    )

    @Suppress("UNCHECKED_CAST")
    val uiState: StateFlow<SettingsUiState> = combine(flows) { v ->
        SettingsUiState(
            theme = v[0] as DDTheme,
            followSystem = v[1] as Boolean,
            animationLevel = v[2] as Int,
            autoSaveGallery = v[3] as Boolean,
            simultaneousDownloads = v[4] as Int,
            autoResume = v[5] as Boolean,
            sequentialDefault = v[6] as Boolean,
            seedAfterDone = v[7] as Boolean,
            wifiOnly = v[8] as Boolean,
            downloadLimitKb = v[9] as Int,
            uploadLimitKb = v[10] as Int,
            maxConnections = v[11] as Int,
            extraTrackers = v[12] as Boolean,
            dhtEnabled = v[13] as Boolean,
            disabledSources = v[14] as Set<String>,
            torznab = TorznabEndpoint.parseAll(v[15] as String),
            searchTimeoutSec = v[16] as Int,
            secureDns = v[17] as Boolean,
            proxyEnabled = v[18] as Boolean,
            proxyHost = v[19] as String,
            proxyPort = v[20] as Int,
            proxyType = v[21] as Int,
            anonymousMode = v[22] as Boolean,
            incognito = v[23] as Boolean,
            failedAlert = v[24] as Boolean,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    private fun io(block: suspend DDPreferences.() -> Unit) {
        viewModelScope.launch { prefs.block() }
    }

    fun setTheme(t: DDTheme) = io { setTheme(t) }
    fun setFollowSystem(f: Boolean) = io { setFollowSystemTheme(f) }
    fun setAnimationLevel(l: Int) = io { setAnimationLevel(l) }

    fun setAutoSaveGallery(v: Boolean) = io { setAutoSaveGallery(v) }
    fun setSimultaneousDownloads(v: Int) = io { setSimultaneousDownloads(v) }
    fun setAutoResume(v: Boolean) = io { setAutoResume(v) }
    fun setSequentialDefault(v: Boolean) = io { setSequentialDefault(v) }
    fun setSeedAfterDone(v: Boolean) = io { setSeedAfterDone(v) }
    fun setWifiOnly(v: Boolean) = io { setWifiOnly(v) }

    fun setDownloadLimitKb(v: Int) = io { setDownloadLimitKb(v) }
    fun setUploadLimitKb(v: Int) = io { setUploadLimitKb(v) }
    fun setMaxConnections(v: Int) = io { setMaxConnections(v) }
    fun setExtraTrackers(v: Boolean) = io { setExtraTrackers(v) }
    fun setDhtEnabled(v: Boolean) = io { setDhtEnabled(v) }

    fun setSourceEnabled(source: TorrentSource, enabled: Boolean) = io { setSourceEnabled(source.name, enabled) }
    fun setSearchTimeout(v: Int) = io { setSearchTimeoutSec(v) }

    fun addTorznab(endpoint: TorznabEndpoint) {
        val list = uiState.value.torznab.filterNot { it.url == endpoint.url } + endpoint
        io { setTorznabEndpoints(TorznabEndpoint.serializeAll(list)) }
    }

    fun removeTorznab(endpoint: TorznabEndpoint) {
        val list = uiState.value.torznab.filterNot { it.url == endpoint.url }
        io { setTorznabEndpoints(TorznabEndpoint.serializeAll(list)) }
    }

    fun setSecureDns(v: Boolean) = io { setSecureDns(v) }
    fun setProxy(enabled: Boolean, host: String, port: Int, type: Int) = io {
        setProxyHost(host.trim())
        setProxyPort(port)
        setProxyType(type)
        setProxyEnabled(enabled && host.isNotBlank())
    }
    fun setProxyEnabled(v: Boolean) = io { setProxyEnabled(v) }
    fun setAnonymousMode(v: Boolean) = io { setAnonymousMode(v) }
    fun setIncognito(v: Boolean) = io { setIncognitoDownloads(v) }
    fun setFailedAlert(v: Boolean) = io { setFailedAlert(v) }

    fun clearSearchHistory() {
        viewModelScope.launch {
            searchHistoryDao.clearAll()
            searchCacheDao.clearAll()
        }
    }
}
