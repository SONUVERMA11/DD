package com.sonu.dd.core.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowCircleDown
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.ArrowCircleDown
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Bottom navigation tab definitions.
 */
enum class BottomNavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    SEARCH("Search", Icons.Rounded.Search, Icons.Outlined.Search),
    DOWNLOADS("Downloads", Icons.Rounded.ArrowCircleDown, Icons.Outlined.ArrowCircleDown),
    LIBRARY("Library", Icons.Rounded.Folder, Icons.Outlined.FolderOpen),
    SETTINGS("Settings", Icons.Rounded.Settings, Icons.Outlined.Settings);
}
