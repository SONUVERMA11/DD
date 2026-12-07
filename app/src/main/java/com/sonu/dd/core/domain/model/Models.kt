package com.sonu.dd.core.domain.model

import kotlinx.serialization.Serializable

/**
 * Unified torrent search result from all sources.
 *
 * [magnetUri] may be empty for sources that only expose the magnet on a detail page;
 * in that case [detailUrl] is set and the magnet is resolved lazily when the user taps
 * the result, which keeps search itself fast.
 */
@Serializable
data class TorrentResult(
    val name: String,
    val size: Long, // bytes
    val sizeFormatted: String,
    val seeds: Int,
    val leeches: Int,
    val infoHash: String,
    val magnetUri: String,
    val source: TorrentSource,
    val quality: String = "",
    val category: TorrentCategory = TorrentCategory.OTHER,
    val uploadDate: String = "",
    val thumbnailUrl: String? = null,
    val detailUrl: String? = null,
    /** Every index that returned this same torrent (filled in when duplicates are merged). */
    val foundOn: List<String> = emptyList(),
    /** Original tracker reported by meta-indexes such as Knaben / Torznab. */
    val origin: String = "",
) {
    val dedupKey: String get() = infoHash.ifBlank { "${source.name}:${name.lowercase()}" }
}

/**
 * Every built-in index. Dead or Cloudflare-walled sites were removed in v2; the
 * Knaben meta-index and user-supplied Torznab (Jackett / Prowlarr) endpoints cover
 * hundreds of additional trackers.
 */
@Serializable
enum class TorrentSource(
    val displayName: String,
    val description: String,
    val defaultEnabled: Boolean = true,
) {
    KNABEN("Knaben", "Meta-index of 30+ trackers (TPB, 1337x, Nyaa, EZTV, RARBG…)"),
    TPB("The Pirate Bay", "apibay JSON API — everything"),
    YTS("YTS", "HD movies with posters"),
    TORRENTS_CSV("Torrents-CSV", "Open DHT-scraped database"),
    BITSEARCH("Bitsearch", "DHT search engine"),
    THE_RARBG("TheRARBG", "RARBG successor — movies, TV, games"),
    LIME_TORRENTS("LimeTorrents", "General torrents"),
    NYAA("Nyaa", "Anime, manga, J-music"),
    EZTV("EZTV", "TV episodes"),
    X1337("1337x", "General (often behind Cloudflare)"),
    INTERNET_ARCHIVE("Internet Archive", "Free & public-domain books, films, music, software"),
    TORZNAB("Torznab", "Your Jackett / Prowlarr — 500+ indexers", defaultEnabled = true);

    companion object {
        fun parse(name: String): TorrentSource =
            entries.firstOrNull { it.name == name } ?: KNABEN
    }
}

@Serializable
enum class TorrentCategory(val displayName: String, val emoji: String) {
    MOVIES("Movies", "🎬"),
    TV("TV", "📺"),
    ANIME("Anime", "🎌"),
    MUSIC("Music", "🎵"),
    BOOKS("Books", "📚"),
    GAMES("Games", "🎮"),
    SOFTWARE("Apps", "🖥️"),
    DOCUMENTS("Docs", "📄"),
    OTHER("Other", "📦");

    companion object {
        fun parse(name: String): TorrentCategory =
            entries.firstOrNull { it.name == name } ?: OTHER

        /** Best-effort mapping of free-form category labels used by indexes. */
        fun fromLabel(label: String?): TorrentCategory {
            val l = label?.lowercase().orEmpty()
            return when {
                l.isBlank() -> OTHER
                "anime" in l -> ANIME
                "tv" in l || "series" in l || "episode" in l -> TV
                "movie" in l || "film" in l || "video" in l -> MOVIES
                "music" in l || "audio" in l || "lossless" in l || "mp3" in l || "flac" in l -> MUSIC
                "book" in l || "comic" in l || "manga" in l || "audiobook" in l -> BOOKS
                "game" in l -> GAMES
                "app" in l || "software" in l || "pc" in l || "unix" in l || "linux" in l ||
                    "windows" in l || "mac" in l || "android" in l -> SOFTWARE
                "doc" in l || "texts" in l -> DOCUMENTS
                else -> OTHER
            }
        }
    }
}

/**
 * Health indicator derived from seed/leech ratio.
 */
enum class TorrentHealth {
    HEALTHY, OK, DEAD;

    companion object {
        fun from(seeds: Int, leeches: Int): TorrentHealth = when {
            seeds >= 10 -> HEALTHY
            seeds >= 2 -> OK
            else -> DEAD
        }
    }
}

/**
 * Active download state.
 */
data class DownloadState(
    val id: String,
    val name: String,
    val magnetUri: String,
    val totalSize: Long,
    val downloadedSize: Long,
    val progress: Float, // 0.0 - 1.0
    val downloadSpeed: Long, // bytes/s
    val uploadSpeed: Long, // bytes/s
    val seeds: Int,
    val peers: Int,
    val eta: Long, // seconds
    val status: DownloadStatus,
    val source: TorrentSource,
    val filePath: String = "",
    val selectedFormat: String = "original",
    val addedTimestamp: Long = System.currentTimeMillis(),
    val sequential: Boolean = false,
    val connections: Int = 0,
    val error: String? = null,
    val files: List<String> = emptyList(),
)

enum class DownloadStatus {
    QUEUED,
    METADATA,
    CHECKING,
    DOWNLOADING,
    PAUSED,
    SEEDING,
    CONVERTING,
    COMPLETED,
    FAILED;

    val isActive: Boolean
        get() = this == DOWNLOADING || this == METADATA || this == CHECKING || this == QUEUED

    val isFinished: Boolean
        get() = this == COMPLETED || this == SEEDING

    val displayName: String
        get() = when (this) {
            QUEUED -> "Queued"
            METADATA -> "Finding peers…"
            CHECKING -> "Checking files…"
            DOWNLOADING -> "Downloading"
            PAUSED -> "Paused"
            SEEDING -> "Seeding"
            CONVERTING -> "Converting…"
            COMPLETED -> "Completed"
            FAILED -> "Failed"
        }

    companion object {
        fun parse(name: String): DownloadStatus = entries.firstOrNull { it.name == name } ?: QUEUED
    }
}

/**
 * Completed download / library item.
 */
data class LibraryItem(
    val id: String,
    val name: String,
    val filePath: String,
    val size: Long,
    val mimeType: String,
    val category: FileCategory,
    val format: String,
    val downloadedAt: Long,
    val thumbnailPath: String? = null,
)

enum class FileCategory(val displayName: String) {
    VIDEO("Videos"),
    AUDIO("Music"),
    BOOK("Books"),
    IMAGE("Images"),
    ARCHIVE("Archives"),
    OTHER("Other");

    companion object {
        fun fromMimeType(mime: String): FileCategory = when {
            mime.startsWith("video/") -> VIDEO
            mime.startsWith("audio/") -> AUDIO
            mime.startsWith("image/") -> IMAGE
            mime.contains("pdf") || mime.contains("epub") || mime.contains("mobi") -> BOOK
            mime.contains("zip") || mime.contains("rar") || mime.contains("7z") || mime.contains("tar") -> ARCHIVE
            else -> OTHER
        }
    }
}
