package com.sonu.dd.feature.search.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonu.dd.core.data.db.SearchHistoryDao
import com.sonu.dd.core.domain.model.TorrentCategory
import com.sonu.dd.core.domain.model.TorrentResult
import com.sonu.dd.core.download.DownloadManager
import com.sonu.dd.core.util.userMessage
import com.sonu.dd.feature.search.data.SourceStatus
import com.sonu.dd.feature.search.data.TorrentSearchAggregator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class SortOption(val label: String) {
    BEST("Best match"),
    SEEDS("Most seeders"),
    SIZE_DESC("Largest"),
    SIZE_ASC("Smallest"),
    NEWEST("Newest"),
    NAME("Name A–Z"),
}

data class SearchFilters(
    val categories: Set<TorrentCategory> = emptySet(),
    val sort: SortOption = SortOption.BEST,
    val minSeeds: Int = 0,
    val quality: String? = null,
)

data class SearchUiState(
    val query: String = "",
    val searchedQuery: String = "",
    val isLoading: Boolean = false,
    val allResults: List<TorrentResult> = emptyList(),
    val results: List<TorrentResult> = emptyList(),
    val sources: List<SourceStatus> = emptyList(),
    val filters: SearchFilters = SearchFilters(),
    val fromCache: Boolean = false,
    val error: String? = null,
    val hasSearched: Boolean = false,
    val resolvingKey: String? = null,
) {
    val availableCategories: List<TorrentCategory>
        get() = allResults.map { it.category }.distinct().sortedBy { it.ordinal }
    val availableQualities: List<String>
        get() = allResults.map { it.quality }.filter { it.isNotBlank() }.distinct()
}

sealed interface SearchEvent {
    data class DownloadStarted(val name: String) : SearchEvent
    data class Message(val text: String) : SearchEvent
}

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val searchAggregator: TorrentSearchAggregator,
    private val searchHistoryDao: SearchHistoryDao,
    private val downloadManager: DownloadManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private val _events = Channel<SearchEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val recentSearches = searchHistoryDao.getRecentSearches()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var searchJob: Job? = null

    fun updateQuery(query: String) = _uiState.update { it.copy(query = query) }

    fun search(query: String = _uiState.value.query, forceRefresh: Boolean = false) {
        val q = query.trim()
        if (q.isBlank()) return
        val current = _uiState.value
        if (!forceRefresh && current.searchedQuery == q && (current.isLoading || current.allResults.isNotEmpty())) return

        searchJob?.cancel()
        _uiState.update {
            it.copy(
                query = q, searchedQuery = q, isLoading = true, error = null, hasSearched = true,
                allResults = emptyList(), results = emptyList(), sources = emptyList(), fromCache = false,
            )
        }
        searchJob = viewModelScope.launch {
            try {
                searchAggregator.search(q, forceRefresh).collect { progress ->
                    _uiState.update { s ->
                        s.copy(
                            allResults = progress.results,
                            results = applyFilters(progress.results, s.filters),
                            sources = progress.sources.sortedBy { it.source.ordinal },
                            isLoading = !progress.done,
                            fromCache = progress.fromCache,
                            error = if (progress.done && progress.results.isEmpty() &&
                                progress.sources.isNotEmpty() &&
                                progress.sources.none { it.state == SourceStatus.State.DONE }
                            ) "Every index failed. Check your connection, or turn on Secure DNS / a proxy in Settings." else null,
                        )
                    }
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _uiState.update { it.copy(isLoading = false, error = e.userMessage()) }
            }
        }
    }

    fun refresh() = search(_uiState.value.searchedQuery.ifBlank { _uiState.value.query }, forceRefresh = true)

    fun setSort(sort: SortOption) = updateFilters { it.copy(sort = sort) }

    fun toggleCategory(category: TorrentCategory) = updateFilters {
        it.copy(categories = if (category in it.categories) it.categories - category else it.categories + category)
    }

    fun setMinSeeds(min: Int) = updateFilters { it.copy(minSeeds = min) }

    fun setQuality(quality: String?) = updateFilters { it.copy(quality = quality) }

    fun clearFilters() = updateFilters { SearchFilters(sort = it.sort) }

    private fun updateFilters(transform: (SearchFilters) -> SearchFilters) = _uiState.update { s ->
        val f = transform(s.filters)
        s.copy(filters = f, results = applyFilters(s.allResults, f))
    }

    private fun applyFilters(list: List<TorrentResult>, f: SearchFilters): List<TorrentResult> {
        val filtered = list.filter { r ->
            (f.categories.isEmpty() || r.category in f.categories) &&
                r.seeds >= f.minSeeds &&
                (f.quality == null || r.quality == f.quality)
        }
        return when (f.sort) {
            SortOption.BEST -> filtered // already ranked by the aggregator
            SortOption.SEEDS -> filtered.sortedByDescending { it.seeds }
            SortOption.SIZE_DESC -> filtered.sortedByDescending { it.size }
            SortOption.SIZE_ASC -> filtered.filter { it.size > 0 }.sortedBy { it.size } + filtered.filter { it.size <= 0 }
            SortOption.NEWEST -> filtered.sortedByDescending { it.uploadDate }
            SortOption.NAME -> filtered.sortedBy { it.name.lowercase() }
        }
    }

    /** Resolves the link if needed (lazy magnet), then starts the download. */
    fun download(result: TorrentResult, sequential: Boolean? = null) {
        if (_uiState.value.resolvingKey != null) return
        _uiState.update { it.copy(resolvingKey = result.dedupKey) }
        viewModelScope.launch {
            try {
                val link = searchAggregator.resolveLink(result)
                if (link.isNullOrBlank()) {
                    _events.send(SearchEvent.Message("${result.source.displayName} didn't give a magnet link for this one. Try another result."))
                    return@launch
                }
                downloadManager.add(link, result.name, result.size, result.source, sequential)
                    .onSuccess { _events.send(SearchEvent.DownloadStarted(result.name)) }
                    .onFailure { _events.send(SearchEvent.Message("Couldn't start: ${it.userMessage()}")) }
            } finally {
                _uiState.update { it.copy(resolvingKey = null) }
            }
        }
    }

    /** Returns a shareable magnet (resolving lazily if needed). */
    suspend fun magnetFor(result: TorrentResult): String? = searchAggregator.resolveLink(result)

    fun deleteSearchHistory(query: String) {
        viewModelScope.launch { searchHistoryDao.deleteSearch(query) }
    }

    fun clearAllHistory() {
        viewModelScope.launch { searchHistoryDao.clearAll() }
    }
}
