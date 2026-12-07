package com.sonu.dd.feature.search.data

import android.util.Log
import com.sonu.dd.core.data.datastore.DDPreferences
import com.sonu.dd.core.data.db.SearchCacheDao
import com.sonu.dd.core.data.db.SearchCacheEntity
import com.sonu.dd.core.data.db.SearchHistoryDao
import com.sonu.dd.core.data.db.SearchHistoryEntity
import com.sonu.dd.core.domain.model.TorrentCategory
import com.sonu.dd.core.domain.model.TorrentResult
import com.sonu.dd.core.domain.model.TorrentSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.text.Normalizer
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ln

/** Status of one index during a search. */
data class SourceStatus(
    val source: TorrentSource,
    val state: State,
    val count: Int = 0,
    val millis: Long = 0,
    val error: String? = null,
) {
    enum class State { RUNNING, DONE, FAILED, TIMEOUT }
}

/** A snapshot emitted every time another index finishes. */
data class SearchProgress(
    val results: List<TorrentResult>,
    val sources: List<SourceStatus>,
    val done: Boolean,
    val fromCache: Boolean = false,
) {
    val finishedCount get() = sources.count { it.state != SourceStatus.State.RUNNING }
}

/**
 * Queries every enabled index in parallel and streams merged, ranked results as each
 * index answers — the first results usually show in well under a second, and a slow
 * or blocked site can never hold up the others (each has its own timeout).
 */
@Singleton
class TorrentSearchAggregator @Inject constructor(
    knaben: KnabenProvider,
    tpb: TpbProvider,
    yts: YtsProvider,
    torrentsCsv: TorrentsCsvProvider,
    bitsearch: BitsearchProvider,
    theRarbg: TheRarbgProvider,
    lime: LimeTorrentsProvider,
    nyaa: NyaaProvider,
    eztv: EztvProvider,
    x1337: X1337Provider,
    archive: InternetArchiveProvider,
    torznab: TorznabProvider,
    private val searchCacheDao: SearchCacheDao,
    private val searchHistoryDao: SearchHistoryDao,
    private val preferences: DDPreferences,
) {
    companion object {
        private const val TAG = "TorrentAggregator"
        private const val CACHE_DURATION_MS = 20 * 60 * 1000L
    }

    private val providers: Map<TorrentSource, SearchProvider> = listOf(
        knaben, tpb, yts, torrentsCsv, bitsearch, theRarbg, lime, nyaa, eztv, x1337, archive, torznab,
    ).associateBy { it.source }

    fun search(rawQuery: String, forceRefresh: Boolean = false): Flow<SearchProgress> = channelFlow {
        val query = rawQuery.trim()
        if (query.isBlank()) {
            send(SearchProgress(emptyList(), emptyList(), done = true))
            return@channelFlow
        }

        if (!preferences.incognitoDownloadsFlow.first()) {
            searchHistoryDao.insertSearch(SearchHistoryEntity(query = query))
        }

        val minTime = System.currentTimeMillis() - CACHE_DURATION_MS
        if (!forceRefresh) {
            val cached = searchCacheDao.getCachedResults(query, minTime)
            if (cached.isNotEmpty()) {
                send(SearchProgress(rank(query, cached.map { it.toDomain() }), emptyList(), done = true, fromCache = true))
                return@channelFlow
            }
        }
        searchCacheDao.clearExpired(minTime)

        val disabled = preferences.disabledSourcesFlow.first()
        val hasTorznab = TorznabEndpoint.parseAll(preferences.torznabEndpointsFlow.first()).isNotEmpty()
        val enabled = providers.values.filter { p ->
            p.source.name !in disabled && (p.source != TorrentSource.TORZNAB || hasTorznab)
        }
        val timeoutMs = preferences.searchTimeoutSecFlow.first() * 1000L

        val lock = Mutex()
        val merged = LinkedHashMap<String, TorrentResult>()
        val statuses = enabled.associate { it.source to SourceStatus(it.source, SourceStatus.State.RUNNING) }.toMutableMap()

        send(SearchProgress(emptyList(), statuses.values.toList(), done = enabled.isEmpty()))

        enabled.forEach { provider ->
            launch(Dispatchers.IO) {
                val start = System.currentTimeMillis()
                var error: String? = null
                val found = withTimeoutOrNull(timeoutMs) {
                    try {
                        provider.search(query)
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        error = e.message ?: e.javaClass.simpleName
                        Log.w(TAG, "${provider.source.displayName} failed: $error")
                        emptyList()
                    }
                }
                val elapsed = System.currentTimeMillis() - start
                val status = when {
                    found == null -> SourceStatus(provider.source, SourceStatus.State.TIMEOUT, millis = elapsed)
                    error != null -> SourceStatus(provider.source, SourceStatus.State.FAILED, millis = elapsed, error = error)
                    else -> SourceStatus(provider.source, SourceStatus.State.DONE, count = found.size, millis = elapsed)
                }
                lock.withLock {
                    found?.forEach { mergeInto(merged, it) }
                    statuses[provider.source] = status
                    val finished = statuses.values.none { it.state == SourceStatus.State.RUNNING }
                    val ranked = rank(query, merged.values.toList())
                    send(SearchProgress(ranked, statuses.values.toList(), done = finished))
                    if (finished && ranked.isNotEmpty()) {
                        runCatching {
                            searchCacheDao.clearQuery(query)
                            searchCacheDao.insertAll(ranked.map { it.toCache(query) })
                        }
                    }
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    /** Turns a result into something the engine can add: a magnet URI or an http(s) .torrent URL. */
    suspend fun resolveLink(result: TorrentResult): String? {
        if (result.magnetUri.isNotBlank()) return result.magnetUri
        val provider = providers[result.source] ?: return null
        return runCatching { provider.resolveLink(result) }
            .onFailure { Log.w(TAG, "resolve failed: ${it.message}") }
            .getOrNull()
    }

    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
    // Merge & rank
    // ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

    private fun mergeInto(map: MutableMap<String, TorrentResult>, incoming: TorrentResult) {
        val key = incoming.dedupKey
        val existing = map[key]
        if (existing == null) {
            map[key] = incoming
            return
        }
        val best = if (incoming.seeds > existing.seeds) incoming else existing
        val other = if (best === incoming) existing else incoming
        map[key] = best.copy(
            seeds = maxOf(existing.seeds, incoming.seeds),
            leeches = maxOf(existing.leeches, incoming.leeches),
            size = if (best.size > 0) best.size else other.size,
            sizeFormatted = best.sizeFormatted.ifBlank { other.sizeFormatted },
            magnetUri = best.magnetUri.ifBlank { other.magnetUri },
            thumbnailUrl = best.thumbnailUrl ?: other.thumbnailUrl,
            category = if (best.category == TorrentCategory.OTHER) other.category else best.category,
            uploadDate = best.uploadDate.ifBlank { other.uploadDate },
            foundOn = (best.foundOn + other.foundOn).distinct(),
        )
    }

    private fun normalize(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()

    /** "Best match": every query word present beats partial matches; then log(seeds), multi-index bonus. */
    fun rank(query: String, results: List<TorrentResult>): List<TorrentResult> {
        val terms = normalize(query).split(' ').filter { it.isNotBlank() }
        if (terms.isEmpty()) return results.sortedByDescending { it.seeds }
        return results
            .map { r ->
                val name = " ${normalize(r.name)} "
                val hits = terms.count { name.contains(it) }
                val relevance = hits.toDouble() / terms.size
                val phraseBonus = if (name.contains(" ${terms.joinToString(" ")} ")) 0.5 else 0.0
                // LimeTorrents publishes inflated seed counts (and many fake uploads, e.g. a 25 MB
                // "DVD ISO" with 1,400 seeds). Unless another index confirms the torrent, don't let
                // its seed count push it to the top. The card still shows the reported number.
                // Internet Archive items carry a placeholder seed count (archive.org web-seeds them),
                // so rank them like a moderately seeded torrent rather than above everything.
                val trustedSeeds = when {
                    r.source == TorrentSource.LIME_TORRENTS && r.foundOn.size <= 1 -> minOf(r.seeds, 10)
                    r.source == TorrentSource.INTERNET_ARCHIVE -> 30
                    else -> r.seeds
                }
                val score = (relevance * relevance + phraseBonus) * 10 +
                    ln(trustedSeeds + 1.0) * 1.2 +
                    (r.foundOn.size - 1).coerceAtMost(4) * 0.4
                r to score
            }
            .filter { it.first.seeds > 0 || it.first.source == TorrentSource.INTERNET_ARCHIVE || it.second > 5 }
            .sortedByDescending { it.second }
            .map { it.first }
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// Mappers
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

private fun SearchCacheEntity.toDomain() = TorrentResult(
    name = name, size = size, sizeFormatted = sizeFormatted, seeds = seeds, leeches = leeches,
    infoHash = infoHash, magnetUri = magnetUri, source = TorrentSource.parse(source),
    quality = quality, category = TorrentCategory.parse(category), uploadDate = uploadDate,
    thumbnailUrl = thumbnailUrl, detailUrl = detailUrl,
    foundOn = foundOn.split('\u001f').filter { it.isNotBlank() }, origin = origin,
)

private fun TorrentResult.toCache(query: String) = SearchCacheEntity(
    query = query, dedupKey = dedupKey, infoHash = infoHash, name = name, size = size,
    sizeFormatted = sizeFormatted, seeds = seeds, leeches = leeches, magnetUri = magnetUri,
    source = source.name, quality = quality, category = category.name, uploadDate = uploadDate,
    thumbnailUrl = thumbnailUrl, detailUrl = detailUrl, foundOn = foundOn.joinToString("\u001f"),
    origin = origin,
)
