package com.sonu.dd.core.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Search cache keyed by (query, result) so the same torrent can be cached for many queries. */
@Entity(tableName = "search_cache", primaryKeys = ["query", "dedupKey"])
data class SearchCacheEntity(
    val query: String,
    val dedupKey: String,
    val infoHash: String,
    val name: String,
    val size: Long,
    val sizeFormatted: String,
    val seeds: Int,
    val leeches: Int,
    val magnetUri: String,
    val source: String,
    val quality: String,
    val category: String,
    val uploadDate: String,
    val thumbnailUrl: String?,
    val detailUrl: String?,
    val foundOn: String,
    val origin: String,
    val cachedAt: Long = System.currentTimeMillis()
)

/**
 * A download. [id] is the lowercase v1 info-hash, which also deduplicates downloads
 * and lets the engine match resume data on restart.
 */
@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val name: String,
    val magnetUri: String,
    val totalSize: Long,
    val downloadedSize: Long,
    val progress: Float,
    val status: String,
    val source: String,
    val filePath: String,
    val selectedFormat: String,
    val addedTimestamp: Long,
    val completedTimestamp: Long? = null,
    val savePath: String = "",
    val sequential: Boolean = false,
    val userPaused: Boolean = false,
)

@Entity(tableName = "library_items")
data class LibraryItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val filePath: String,
    val size: Long,
    val mimeType: String,
    val category: String,
    val format: String,
    val downloadedAt: Long,
    val thumbnailPath: String?,
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val timestamp: Long = System.currentTimeMillis()
)
