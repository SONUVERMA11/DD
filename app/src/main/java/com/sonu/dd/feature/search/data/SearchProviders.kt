package com.sonu.dd.feature.search.data

import com.sonu.dd.core.data.datastore.DDPreferences
import com.sonu.dd.core.domain.model.TorrentCategory
import com.sonu.dd.core.domain.model.TorrentResult
import com.sonu.dd.core.domain.model.TorrentSource
import com.sonu.dd.core.util.FileUtils
import com.sonu.dd.core.util.buildMagnetUri
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * One torrent index. Implementations must be fast and must never throw for
 * "no results" — throwing is reserved for real failures so the UI can show them.
 */
interface SearchProvider {
    val source: TorrentSource

    suspend fun search(query: String): List<TorrentResult>

    /**
     * Returns a magnet URI or an http(s) .torrent URL for a result whose [TorrentResult.magnetUri]
     * is empty. Called lazily when the user picks the result.
     */
    suspend fun resolveLink(result: TorrentResult): String? = null
}

private fun result(
    name: String,
    size: Long,
    seeds: Int,
    leeches: Int,
    infoHash: String,
    magnet: String,
    source: TorrentSource,
    category: TorrentCategory = TorrentCategory.OTHER,
    uploadDate: String = "",
    thumbnail: String? = null,
    detailUrl: String? = null,
    origin: String = "",
    sizeText: String? = null,
): TorrentResult {
    val hash = infoHash.lowercase()
    val finalMagnet = magnet.ifBlank { if (hash.length == 40) buildMagnetUri(hash, name) else "" }
    val cat = if (category == TorrentCategory.OTHER) guessCategory(name) else category
    return TorrentResult(
        name = name.trim(),
        size = size,
        sizeFormatted = if (size > 0) FileUtils.formatSize(size) else sizeText.orEmpty(),
        seeds = seeds.coerceAtLeast(0),
        leeches = leeches.coerceAtLeast(0),
        infoHash = hash,
        magnetUri = finalMagnet,
        source = source,
        quality = FileUtils.extractQuality(name),
        category = cat,
        uploadDate = uploadDate,
        thumbnailUrl = thumbnail,
        detailUrl = detailUrl,
        foundOn = listOf(origin.ifBlank { source.displayName }),
        origin = origin,
    )
}

private val TV_REGEX = Regex("\\bS\\d{1,2}E\\d{1,3}\\b|\\bS\\d{1,2}\\b.*\\b(complete|season)\\b", RegexOption.IGNORE_CASE)
private val VIDEO_HINTS = listOf("1080p", "720p", "2160p", "480p", "bluray", "web-dl", "webrip", "hdrip", "x264", "x265", "hevc", "dvdrip", "brrip")

/** Guesses a category from a torrent name when an index doesn't give one. */
fun guessCategory(name: String): TorrentCategory {
    val l = name.lowercase()
    return when {
        TV_REGEX.containsMatchIn(name) -> TorrentCategory.TV
        VIDEO_HINTS.any { it in l } -> TorrentCategory.MOVIES
        listOf("flac", "mp3", "320kbps", "discography", "album", "ost").any { it in l } -> TorrentCategory.MUSIC
        listOf("epub", "pdf", "mobi", "azw3", "ebook", "audiobook").any { it in l } -> TorrentCategory.BOOKS
        listOf("repack", "fitgirl", "dodi", "gog", "codex", "plaza", "elamigos").any { it in l } -> TorrentCategory.GAMES
        listOf(".iso", "x64", "x86", "portable", "activated", ".apk", "linux", "windows", "macos").any { it in l } -> TorrentCategory.SOFTWARE
        else -> TorrentCategory.OTHER
    }
}

private fun unixToDate(seconds: Long?): String {
    if (seconds == null || seconds <= 0) return ""
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(seconds * 1000))
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// Knaben — meta-index over 30+ trackers (JSON API, very fast)
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Serializable
private data class KnabenResponse(val hits: List<KnabenHit> = emptyList())

@Serializable
private data class KnabenHit(
    val title: String? = null,
    val hash: String? = null,
    val bytes: Long? = null,
    val seeders: Int? = null,
    val peers: Int? = null,
    val magnetUrl: String? = null,
    val link: String? = null,
    val details: String? = null,
    val category: String? = null,
    val tracker: String? = null,
    val date: String? = null,
)

@Singleton
class KnabenProvider @Inject constructor(
    private val http: SearchHttp,
    private val json: Json,
) : SearchProvider {
    override val source = TorrentSource.KNABEN

    override suspend fun search(query: String): List<TorrentResult> {
        val body = buildJsonObject {
            put("search_type", "100%")
            put("search_field", "title")
            put("query", query)
            put("order_by", "seeders")
            put("order_direction", "desc")
            put("size", 150)
            put("hide_unsafe", true)
            put("hide_xxx", true)
        }.toString()
        val text = http.withMirrors("knaben", listOf("https://api.knaben.org/v1", "https://api.knaben.eu/v1")) {
            http.postJson(it, body)
        }
        return json.decodeFromString<KnabenResponse>(text).hits.mapNotNull { h ->
            val title = h.title ?: return@mapNotNull null
            val hash = extractInfoHash(h.hash ?: h.magnetUrl)
            val magnet = h.magnetUrl ?: ""
            if (hash.isBlank() && magnet.isBlank() && h.link.isNullOrBlank()) return@mapNotNull null
            result(
                name = title, size = h.bytes ?: 0, seeds = h.seeders ?: 0, leeches = h.peers ?: 0,
                infoHash = hash, magnet = magnet, source = source,
                category = TorrentCategory.fromLabel(h.category),
                uploadDate = h.date?.take(10).orEmpty(),
                detailUrl = if (hash.isBlank() && magnet.isBlank()) h.link else h.details,
                origin = h.tracker.orEmpty(),
            )
        }
    }

    override suspend fun resolveLink(result: TorrentResult): String? = result.detailUrl
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// The Pirate Bay — apibay JSON
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Serializable
private data class TpbItem(
    val id: String = "",
    val name: String = "",
    @SerialName("info_hash") val infoHash: String = "",
    val leechers: String = "0",
    val seeders: String = "0",
    val size: String = "0",
    val added: String = "0",
    val category: String = "",
)

@Singleton
class TpbProvider @Inject constructor(
    private val http: SearchHttp,
    private val json: Json,
) : SearchProvider {
    override val source = TorrentSource.TPB

    override suspend fun search(query: String): List<TorrentResult> {
        val text = http.withMirrors("tpb", listOf("https://apibay.org")) {
            http.getText("$it/q.php?q=${query.urlEncode()}&cat=0")
        }
        return json.decodeFromString<List<TpbItem>>(text)
            .filter { it.id != "0" && it.infoHash.length == 40 }
            .map {
                result(
                    name = it.name, size = it.size.toLongOrNull() ?: 0,
                    seeds = parseCount(it.seeders), leeches = parseCount(it.leechers),
                    infoHash = it.infoHash, magnet = "", source = source,
                    category = tpbCategory(it.category),
                    uploadDate = unixToDate(it.added.toLongOrNull()),
                )
            }
    }

    private fun tpbCategory(cat: String): TorrentCategory = when {
        cat == "208" || cat == "205" -> TorrentCategory.TV
        cat.startsWith("2") -> TorrentCategory.MOVIES
        cat.startsWith("1") -> TorrentCategory.MUSIC
        cat == "601" -> TorrentCategory.BOOKS
        cat.startsWith("3") -> TorrentCategory.SOFTWARE
        cat.startsWith("4") -> TorrentCategory.GAMES
        else -> TorrentCategory.OTHER
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// YTS — movie API (base URL moved; mirrors tried in order)
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Serializable private data class YtsResponse(val data: YtsData? = null)
@Serializable private data class YtsData(val movies: List<YtsMovie>? = null)
@Serializable
private data class YtsMovie(
    val title: String = "",
    @SerialName("title_long") val titleLong: String = "",
    @SerialName("medium_cover_image") val cover: String = "",
    val torrents: List<YtsTorrent>? = null,
)
@Serializable
private data class YtsTorrent(
    val hash: String = "",
    val quality: String = "",
    val type: String = "",
    @SerialName("video_codec") val codec: String = "",
    @SerialName("size_bytes") val sizeBytes: Long = 0,
    val seeds: Int = 0,
    val peers: Int = 0,
    @SerialName("date_uploaded_unix") val uploaded: Long = 0,
)

@Singleton
class YtsProvider @Inject constructor(
    private val http: SearchHttp,
    private val json: Json,
) : SearchProvider {
    override val source = TorrentSource.YTS
    private val mirrors = listOf(
        "https://movies-api.accel.li/api/v2",
        "https://yts.lt/api/v2",
        "https://yts.mx/api/v2",
    )

    override suspend fun search(query: String): List<TorrentResult> {
        val text = http.withMirrors("yts", mirrors, isGood = { it.contains("\"status\":\"ok\"") }) {
            http.getText("$it/list_movies.json?query_term=${query.urlEncode()}&limit=30&sort_by=seeds")
        }
        val movies = json.decodeFromString<YtsResponse>(text).data?.movies.orEmpty()
        return movies.flatMap { m ->
            m.torrents.orEmpty().filter { it.hash.length == 40 }.map { t ->
                result(
                    name = "${m.titleLong} [${t.quality}] [${t.type.uppercase()}] ${t.codec}".trim(),
                    size = t.sizeBytes, seeds = t.seeds, leeches = t.peers,
                    infoHash = t.hash, magnet = "", source = source,
                    category = TorrentCategory.MOVIES,
                    uploadDate = unixToDate(t.uploaded),
                    thumbnail = m.cover.ifBlank { null },
                )
            }
        }
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// Torrents-CSV — open database (JSON)
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Serializable private data class CsvResponse(val torrents: List<CsvTorrent> = emptyList())
@Serializable
private data class CsvTorrent(
    val infohash: String = "",
    val name: String = "",
    @SerialName("size_bytes") val sizeBytes: Long = 0,
    @SerialName("created_unix") val created: Long = 0,
    val seeders: Int = 0,
    val leechers: Int = 0,
)

@Singleton
class TorrentsCsvProvider @Inject constructor(
    private val http: SearchHttp,
    private val json: Json,
) : SearchProvider {
    override val source = TorrentSource.TORRENTS_CSV

    override suspend fun search(query: String): List<TorrentResult> {
        val text = http.withMirrors("csv", listOf("https://torrents-csv.com")) {
            http.getText("$it/service/search?q=${query.urlEncode()}&size=100")
        }
        return json.decodeFromString<CsvResponse>(text).torrents.map {
            result(
                name = it.name, size = it.sizeBytes, seeds = it.seeders, leeches = it.leechers,
                infoHash = it.infohash, magnet = "", source = source,
                uploadDate = unixToDate(it.created),
            )
        }
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// Bitsearch — HTML
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Singleton
class BitsearchProvider @Inject constructor(private val http: SearchHttp) : SearchProvider {
    override val source = TorrentSource.BITSEARCH

    override suspend fun search(query: String): List<TorrentResult> {
        val (base, html) = http.withMirrors("bitsearch", listOf("https://bitsearch.to", "https://bitsearch.eu")) {
            it to http.getText("$it/search?q=${query.urlEncode()}&sort=seeders")
        }
        val doc = Jsoup.parse(html, base)
        val cards = doc.select("div.torrent-result-card").ifEmpty { doc.select("li.search-result") }
        return cards.mapNotNull { card ->
            val titleEl = card.selectFirst("h3 a, h5.title a") ?: return@mapNotNull null
            val magnet = card.selectFirst("a[href^=magnet:]")?.attr("href").orEmpty()
            val hash = extractInfoHash(magnet.ifBlank { card.selectFirst("a[href*=/download/torrent/]")?.attr("href") })
            if (hash.isBlank()) return@mapNotNull null
            val metaSpans = card.select("div.torrent-result-meta span > span, div.stats div span")
            val sizeText = metaSpans.map { it.text() }.firstOrNull { Regex("\\d\\s*(KB|MB|GB|TB)", RegexOption.IGNORE_CASE).containsMatchIn(it) }
            val categoryText = metaSpans.firstOrNull()?.text()
            result(
                name = titleEl.text(), size = parseSize(sizeText),
                seeds = parseCount(card.selectFirst("[data-swarm-field=seeders]")?.text()),
                leeches = parseCount(card.selectFirst("[data-swarm-field=leechers]")?.text()),
                infoHash = hash, magnet = magnet, source = source,
                category = TorrentCategory.fromLabel(categoryText),
                detailUrl = titleEl.absUrl("href"),
                sizeText = sizeText,
            )
        }
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// TheRARBG — HTML list, magnet on detail page (resolved lazily)
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Singleton
class TheRarbgProvider @Inject constructor(private val http: SearchHttp) : SearchProvider {
    override val source = TorrentSource.THE_RARBG

    override suspend fun search(query: String): List<TorrentResult> {
        val (base, html) = http.withMirrors("therarbg", listOf("https://therarbg.com", "https://therarbg.to")) {
            it to http.getText("$it/get-posts/keywords:${query.urlEncode()}/")
        }
        val doc = Jsoup.parse(html, base)
        return doc.select("tr.list-entry").mapNotNull { row ->
            val link = row.selectFirst("td.n a") ?: return@mapNotNull null
            val sizeText = row.selectFirst("td.s")?.text()
            result(
                name = link.attr("title").ifBlank { link.text() },
                size = parseSize(sizeText),
                seeds = parseCount(row.selectFirst("td.se")?.text()),
                leeches = parseCount(row.selectFirst("td.le")?.text()),
                infoHash = "", magnet = "", source = source,
                category = TorrentCategory.fromLabel(row.selectFirst("td.k")?.text()),
                uploadDate = row.selectFirst("td.d")?.text().orEmpty(),
                detailUrl = link.absUrl("href"),
                sizeText = sizeText,
            )
        }
    }

    override suspend fun resolveLink(result: TorrentResult): String? =
        result.detailUrl?.let { url -> magnetFromPage(http, url) }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// LimeTorrents — HTML (hash is in the list's .torrent link, no detail fetch needed)
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Singleton
class LimeTorrentsProvider @Inject constructor(private val http: SearchHttp) : SearchProvider {
    override val source = TorrentSource.LIME_TORRENTS

    override suspend fun search(query: String): List<TorrentResult> {
        val slug = query.trim().replace(Regex("\\s+"), "-").urlEncode()
        val (base, html) = http.withMirrors(
            "lime", listOf("https://www.limetorrents.lol", "https://www.limetorrents.fun", "https://www.limetorrents.pro"),
        ) { it to http.getText("$it/search/all/$slug/seeds/1/") }
        val doc = Jsoup.parse(html, base)
        return doc.select("table.table2 tr").mapNotNull { row ->
            val nameCell = row.selectFirst("td.tdleft div.tt-name") ?: return@mapNotNull null
            val links = nameCell.select("a")
            val hash = extractInfoHash(links.firstOrNull()?.attr("href"))
            val titleLink = links.lastOrNull() ?: return@mapNotNull null
            if (hash.isBlank()) return@mapNotNull null
            val normals = row.select("td.tdnormal")
            val sizeText = normals.getOrNull(1)?.text()
            result(
                name = titleLink.text(), size = parseSize(sizeText),
                seeds = parseCount(row.selectFirst("td.tdseed")?.text()),
                leeches = parseCount(row.selectFirst("td.tdleech")?.text()),
                infoHash = hash, magnet = "", source = source,
                category = TorrentCategory.fromLabel(normals.getOrNull(0)?.text()?.substringAfter(" in ", "")),
                detailUrl = titleLink.absUrl("href"),
                sizeText = sizeText,
            )
        }
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// Nyaa — RSS (lighter & more stable than HTML)
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Singleton
class NyaaProvider @Inject constructor(private val http: SearchHttp) : SearchProvider {
    override val source = TorrentSource.NYAA

    override suspend fun search(query: String): List<TorrentResult> {
        val xml = http.withMirrors("nyaa", listOf("https://nyaa.si", "https://nyaa.land")) {
            http.getText("$it/?page=rss&q=${query.urlEncode()}&c=0_0&f=0&s=seeders&o=desc")
        }
        val doc = Jsoup.parse(xml, "", Parser.xmlParser())
        return doc.select("item").mapNotNull { item ->
            val title = item.selectFirst("title")?.text() ?: return@mapNotNull null
            val hash = item.selectFirst("nyaa|infoHash")?.text().orEmpty()
            if (hash.length != 40) return@mapNotNull null
            val nyaaCategory = item.selectFirst("nyaa|category")?.text()
            result(
                name = title,
                size = parseSize(item.selectFirst("nyaa|size")?.text()),
                seeds = parseCount(item.selectFirst("nyaa|seeders")?.text()),
                leeches = parseCount(item.selectFirst("nyaa|leechers")?.text()),
                infoHash = hash, magnet = "", source = source,
                category = when {
                    nyaaCategory == null -> TorrentCategory.ANIME
                    "Audio" in nyaaCategory -> TorrentCategory.MUSIC
                    "Literature" in nyaaCategory -> TorrentCategory.BOOKS
                    "Software" in nyaaCategory -> TorrentCategory.SOFTWARE
                    else -> TorrentCategory.ANIME
                },
                uploadDate = item.selectFirst("pubDate")?.text()?.take(16).orEmpty(),
                detailUrl = item.selectFirst("guid")?.text(),
            )
        }
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// EZTV — HTML (best effort; often behind Cloudflare)
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Singleton
class EztvProvider @Inject constructor(private val http: SearchHttp) : SearchProvider {
    override val source = TorrentSource.EZTV

    override suspend fun search(query: String): List<TorrentResult> {
        val slug = query.trim().replace(Regex("\\s+"), "-").urlEncode()
        val (base, html) = http.withMirrors(
            "eztv", listOf("https://eztvx.to", "https://eztv.re", "https://eztv.wf", "https://eztv.tf"),
        ) { it to http.getText("$it/search/$slug") }
        val doc = Jsoup.parse(html, base)
        return doc.select("tr.forum_header_border").mapNotNull { row ->
            val magnet = row.selectFirst("a.magnet[href^=magnet:], a[href^=magnet:]")?.attr("href") ?: return@mapNotNull null
            val name = row.selectFirst("a.epinfo")?.text() ?: row.select("td").getOrNull(1)?.text() ?: return@mapNotNull null
            val cells = row.select("td")
            val sizeText = cells.getOrNull(3)?.text()
            result(
                name = name, size = parseSize(sizeText),
                seeds = parseCount(cells.getOrNull(5)?.text()), leeches = 0,
                infoHash = extractInfoHash(magnet), magnet = magnet, source = source,
                category = TorrentCategory.TV, sizeText = sizeText,
            )
        }
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// 1337x — HTML list, magnet resolved lazily (best effort; often behind Cloudflare)
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Singleton
class X1337Provider @Inject constructor(private val http: SearchHttp) : SearchProvider {
    override val source = TorrentSource.X1337

    override suspend fun search(query: String): List<TorrentResult> {
        val (base, html) = http.withMirrors(
            "1337x", listOf("https://1337x.to", "https://1337x.st", "https://x1337x.ws", "https://1337x.gd"),
        ) { it to http.getText("$it/sort-search/${query.urlEncode()}/seeders/desc/1/") }
        val doc = Jsoup.parse(html, base)
        return doc.select("table.table-list tbody tr").mapNotNull { row ->
            val link = row.select("td.name a").lastOrNull() ?: return@mapNotNull null
            val sizeText = row.selectFirst("td.size")?.ownText()
            result(
                name = link.text(), size = parseSize(sizeText),
                seeds = parseCount(row.selectFirst("td.seeds")?.text()),
                leeches = parseCount(row.selectFirst("td.leeches")?.text()),
                infoHash = "", magnet = "", source = source,
                uploadDate = row.selectFirst("td.coll-date")?.text().orEmpty(),
                detailUrl = link.absUrl("href"), sizeText = sizeText,
            )
        }
    }

    override suspend fun resolveLink(result: TorrentResult): String? =
        result.detailUrl?.let { magnetFromPage(http, it) }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// Internet Archive — free, legal content; every item ships an official .torrent with web seeds
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Serializable private data class IaResponse(val response: IaInner? = null)
@Serializable private data class IaInner(val docs: List<IaDoc> = emptyList())
@Serializable
private data class IaDoc(
    val identifier: String = "",
    val title: JsonElement? = null,
    @SerialName("item_size") val itemSize: Long? = null,
    val downloads: Long? = null,
    val mediatype: String? = null,
    val year: JsonElement? = null,
)

/** archive.org returns some fields as either a string or an array of strings. */
private fun JsonElement?.firstString(): String? = when (this) {
    is JsonPrimitive -> contentOrNull
    is JsonArray -> firstOrNull()?.let { (it as? JsonPrimitive)?.contentOrNull }
    else -> null
}

@Singleton
class InternetArchiveProvider @Inject constructor(
    private val http: SearchHttp,
    private val json: Json,
) : SearchProvider {
    override val source = TorrentSource.INTERNET_ARCHIVE

    override suspend fun search(query: String): List<TorrentResult> {
        // Only items that actually ship a torrent file, otherwise the download would 404.
        val q = "($query) AND mediatype:(movies OR audio OR texts OR software OR image) AND format:(\"Archive BitTorrent\")".urlEncode()
        val url = "https://archive.org/advancedsearch.php?q=$q" +
            "&fl%5B%5D=identifier&fl%5B%5D=title&fl%5B%5D=item_size&fl%5B%5D=downloads&fl%5B%5D=mediatype&fl%5B%5D=year" +
            "&sort%5B%5D=downloads+desc&rows=40&page=1&output=json"
        val docs = json.decodeFromString<IaResponse>(http.getText(url)).response?.docs.orEmpty()
        return docs.filter { it.identifier.isNotBlank() }.map { d ->
            val title = d.title.firstString() ?: d.identifier
            result(
                name = title, size = d.itemSize ?: 0,
                // Archive torrents always have HTTP web seeds, so they never go "dead".
                seeds = ((d.downloads ?: 0) / 100).toInt().coerceIn(1, 999), leeches = 0,
                infoHash = "", magnet = "", source = source,
                category = when (d.mediatype) {
                    "movies" -> TorrentCategory.MOVIES
                    "audio" -> TorrentCategory.MUSIC
                    "texts" -> TorrentCategory.BOOKS
                    "software" -> TorrentCategory.SOFTWARE
                    else -> TorrentCategory.OTHER
                },
                uploadDate = d.year.firstString().orEmpty(),
                thumbnail = "https://archive.org/services/img/${d.identifier}",
                detailUrl = "https://archive.org/download/${d.identifier}/${d.identifier}_archive.torrent",
                origin = "Internet Archive (web seed)",
            )
        }
    }

    override suspend fun resolveLink(result: TorrentResult): String? = result.detailUrl
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// Torznab — any Jackett / Prowlarr / NZBHydra endpoint the user adds (500+ indexers)
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

data class TorznabEndpoint(val name: String, val url: String, val apiKey: String) {
    fun serialize() = listOf(name, url, apiKey).joinToString("|") { it.replace("|", "") }

    companion object {
        fun parseAll(text: String): List<TorznabEndpoint> = text.lines().mapNotNull { line ->
            val parts = line.split("|")
            if (parts.size < 2 || parts[1].isBlank()) null
            else TorznabEndpoint(parts[0].ifBlank { "Torznab" }, parts[1].trim(), parts.getOrElse(2) { "" }.trim())
        }

        fun serializeAll(list: List<TorznabEndpoint>) = list.joinToString("\n") { it.serialize() }
    }
}

@Singleton
class TorznabProvider @Inject constructor(
    private val http: SearchHttp,
    private val preferences: DDPreferences,
) : SearchProvider {
    override val source = TorrentSource.TORZNAB

    override suspend fun search(query: String): List<TorrentResult> {
        val endpoints = TorznabEndpoint.parseAll(preferences.torznabEndpointsFlow.first())
        if (endpoints.isEmpty()) return emptyList()
        return coroutineScope {
            endpoints.map { ep -> async { runCatching { searchEndpoint(ep, query) }.getOrDefault(emptyList()) } }
                .awaitAll().flatten()
        }
    }

    private suspend fun searchEndpoint(ep: TorznabEndpoint, query: String): List<TorrentResult> {
        val base = ep.url.trimEnd('/').let { if (it.endsWith("/api")) it else "$it/api" }
        val sep = if ('?' in base) "&" else "?"
        val url = "$base${sep}t=search&q=${query.urlEncode()}&limit=100" +
            (if (ep.apiKey.isNotBlank()) "&apikey=${ep.apiKey.urlEncode()}" else "")
        val doc = Jsoup.parse(http.getText(url), "", Parser.xmlParser())
        return doc.select("item").mapNotNull { item ->
            val title = item.selectFirst("title")?.text() ?: return@mapNotNull null
            fun attr(name: String) = item.select("torznab|attr, newznab|attr")
                .firstOrNull { it.attr("name").equals(name, true) }?.attr("value")
            val link = item.selectFirst("link")?.text().orEmpty()
            val enclosure = item.selectFirst("enclosure")?.attr("url").orEmpty()
            val magnet = attr("magneturl") ?: listOf(link, enclosure).firstOrNull { it.startsWith("magnet:") } ?: ""
            val seeders = parseCount(attr("seeders"))
            val peers = parseCount(attr("peers"))
            val hash = extractInfoHash(attr("infohash") ?: magnet)
            result(
                name = title,
                size = item.selectFirst("size")?.text()?.toLongOrNull() ?: attr("size")?.toLongOrNull() ?: 0,
                seeds = seeders, leeches = (peers - seeders).coerceAtLeast(0),
                infoHash = hash, magnet = magnet, source = source,
                category = TorrentCategory.fromLabel(item.selectFirst("category")?.text()),
                uploadDate = item.selectFirst("pubDate")?.text()?.take(16).orEmpty(),
                detailUrl = if (magnet.isBlank()) enclosure.ifBlank { link } else item.selectFirst("comments")?.text(),
                origin = item.selectFirst("jackettindexer, prowlarrindexer")?.text()?.let { "$it via ${ep.name}" } ?: ep.name,
            )
        }
    }

    override suspend fun resolveLink(result: TorrentResult): String? = result.detailUrl
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// Shared
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

private suspend fun magnetFromPage(http: SearchHttp, url: String): String? {
    val doc = Jsoup.parse(http.getText(url), url)
    return doc.selectFirst("a[href^=magnet:]")?.attr("href")
        ?: Regex("magnet:\\?xt=urn:btih:[^\"'<\\s]+").find(doc.html())?.value?.replace("&amp;", "&")
}
