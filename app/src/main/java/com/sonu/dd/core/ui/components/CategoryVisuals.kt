package com.sonu.dd.core.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.sonu.dd.core.domain.model.FileCategory
import com.sonu.dd.core.domain.model.TorrentCategory
import com.sonu.dd.core.ui.theme.TileColors

/** One glyph and one tile colour per category, used everywhere instead of emoji. */
val TorrentCategory.icon: ImageVector
    get() = when (this) {
        TorrentCategory.MOVIES -> Icons.Rounded.Movie
        TorrentCategory.TV -> Icons.Rounded.Tv
        TorrentCategory.ANIME -> Icons.Rounded.Tv
        TorrentCategory.MUSIC -> Icons.Rounded.MusicNote
        TorrentCategory.BOOKS -> Icons.Rounded.MenuBook
        TorrentCategory.GAMES -> Icons.Rounded.SportsEsports
        TorrentCategory.SOFTWARE -> Icons.Rounded.Computer
        TorrentCategory.DOCUMENTS -> Icons.Rounded.Description
        TorrentCategory.OTHER -> Icons.Rounded.Inventory2
    }

val TorrentCategory.tint: Color
    get() = when (this) {
        TorrentCategory.MOVIES -> TileColors.Pink
        TorrentCategory.TV -> TileColors.Indigo
        TorrentCategory.ANIME -> TileColors.Red
        TorrentCategory.MUSIC -> TileColors.Purple
        TorrentCategory.BOOKS -> TileColors.Orange
        TorrentCategory.GAMES -> TileColors.Green
        TorrentCategory.SOFTWARE -> TileColors.Blue
        TorrentCategory.DOCUMENTS -> TileColors.Teal
        TorrentCategory.OTHER -> TileColors.Gray
    }

val FileCategory.icon: ImageVector
    get() = when (this) {
        FileCategory.VIDEO -> Icons.Rounded.Movie
        FileCategory.AUDIO -> Icons.Rounded.MusicNote
        FileCategory.BOOK -> Icons.Rounded.MenuBook
        FileCategory.IMAGE -> Icons.Rounded.Image
        FileCategory.ARCHIVE -> Icons.Rounded.Archive
        FileCategory.OTHER -> Icons.Rounded.Inventory2
    }

val FileCategory.tint: Color
    get() = when (this) {
        FileCategory.VIDEO -> TileColors.Pink
        FileCategory.AUDIO -> TileColors.Purple
        FileCategory.BOOK -> TileColors.Orange
        FileCategory.IMAGE -> TileColors.Cyan
        FileCategory.ARCHIVE -> TileColors.Brown
        FileCategory.OTHER -> TileColors.Gray
    }

fun fileCategoryOf(name: String): FileCategory = FileCategory.entries.firstOrNull { it.name == name } ?: FileCategory.OTHER
