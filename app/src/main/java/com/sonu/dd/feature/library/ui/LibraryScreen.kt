package com.sonu.dd.feature.library.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Environment
import android.os.StatFs
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import com.sonu.dd.core.data.db.LibraryItemEntity
import com.sonu.dd.core.ui.components.DDCard
import com.sonu.dd.core.ui.components.EmptyState
import com.sonu.dd.core.ui.components.GroupDivider
import com.sonu.dd.core.ui.components.IconTile
import com.sonu.dd.core.ui.components.LargeTitle
import com.sonu.dd.core.ui.components.Pill
import com.sonu.dd.core.ui.components.SegmentedControl
import com.sonu.dd.core.ui.components.SoftIconButton
import com.sonu.dd.core.ui.components.fileCategoryOf
import com.sonu.dd.core.ui.components.icon
import com.sonu.dd.core.ui.components.tint
import com.sonu.dd.core.ui.theme.DDShapes
import com.sonu.dd.core.ui.theme.DDThemeColors
import com.sonu.dd.core.util.FileUtils
import java.io.File

private val TABS = listOf("All", "Videos", "Music", "Books", "Other")

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel = hiltViewModel(),
    modifier: Modifier = Modifier,
) {
    val colors = DDThemeColors.current
    val context = LocalContext.current
    val items by viewModel.filteredItems.collectAsState()
    val allItems by viewModel.allItems.collectAsState()
    val totalSize by viewModel.totalSize.collectAsState()
    val selectedTab by viewModel.selectedTab.collectAsState()
    val viewMode by viewModel.libraryView.collectAsState()
    var removeTarget by remember { mutableStateOf<LibraryItemEntity?>(null) }

    val storage = remember(totalSize) { deviceStorage() }
    val used = totalSize ?: 0L

    Column(modifier.fillMaxSize().background(colors.background)) {
        LargeTitle(
            "Library",
            subtitle = if (allItems.isEmpty()) "Finished downloads land here"
            else "${allItems.size} ${if (allItems.size == 1) "file" else "files"} · ${FileUtils.formatSize(used)}",
        ) {
            SoftIconButton(
                if (viewMode == 0) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                "Switch layout", { viewModel.toggleView() }, size = 40.dp,
            )
        }

        // Storage card: what DD holds against the space left on the phone.
        if (storage != null) {
            DDCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Storage", style = MaterialTheme.typography.titleSmall, color = colors.onSurface, modifier = Modifier.weight(1f))
                        Text("${FileUtils.formatSize(storage.free)} free", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                    }
                    Spacer(Modifier.height(12.dp))
                    val usedByOthers = (storage.total - storage.free - used).coerceAtLeast(0L)
                    Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(colors.surfaceVariant)) {
                        val ddFrac = (used.toFloat() / storage.total).coerceIn(0f, 1f)
                        val otherFrac = (usedByOthers.toFloat() / storage.total).coerceIn(0f, 1f - ddFrac)
                        if (ddFrac > 0f) Box(Modifier.fillMaxWidth(ddFrac.coerceAtLeast(0.01f)).height(10.dp).background(Brush.horizontalGradient(colors.accentGradient)))
                        if (otherFrac > 0f) Box(Modifier.fillMaxWidth(otherFrac / (1f - ddFrac).coerceAtLeast(0.01f)).height(10.dp).background(colors.textTertiary.copy(alpha = 0.45f)))
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Legend(colors.accent, "DD · ${FileUtils.formatSize(used)}")
                        Legend(colors.textTertiary.copy(alpha = 0.6f), "Other apps · ${FileUtils.formatSize(usedByOthers)}")
                    }
                }
            }
        }

        SegmentedControl(TABS, TABS.indexOf(selectedTab).coerceAtLeast(0), { viewModel.selectTab(TABS[it]) }, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))

        when {
            items.isEmpty() -> Box(Modifier.fillMaxSize().padding(bottom = 90.dp), contentAlignment = Alignment.Center) {
                EmptyState(
                    Icons.Rounded.FolderOpen,
                    if (allItems.isEmpty()) "Your library is empty" else "Nothing in ${selectedTab.lowercase()}",
                    if (allItems.isEmpty()) "Finished downloads appear here. Tap one to open it in any app." else "Pick another tab, or download something new.",
                )
            }
            viewMode == 0 -> LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 130.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(items, key = { it.id }) { item ->
                    GridItem(item, onClick = { openFile(context, item) }, onLongClick = { removeTarget = item })
                }
                item(span = { GridItemSpan(2) }) { Footer() }
            }
            else -> LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 130.dp)) {
                item {
                    DDCard(Modifier.fillMaxWidth(), shape = DDShapes.group) {
                        items.forEachIndexed { i, item ->
                            ListItemRow(item, onClick = { openFile(context, item) }, onLongClick = { removeTarget = item })
                            if (i < items.lastIndex) GroupDivider(indent = 72.dp)
                        }
                    }
                }
                item { Footer() }
            }
        }
    }

    removeTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            containerColor = colors.surfaceElevated, shape = DDShapes.card,
            titleContentColor = colors.onSurface, textContentColor = colors.textSecondary,
            title = { Text("Remove from library?") },
            text = { Text("${target.name}\n\nThe file itself stays on your phone.") },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteItem(target.id); removeTarget = null }) { Text("Remove", color = colors.error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { removeTarget = null }) { Text("Cancel", color = colors.accent) } },
        )
    }
}

@Composable
private fun Footer() {
    Text(
        "Hold a file to remove it from the list. Files live in Download/DD.",
        style = MaterialTheme.typography.bodySmall, color = DDThemeColors.current.textTertiary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
    )
}

@Composable
private fun Legend(color: androidx.compose.ui.graphics.Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(color))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = DDThemeColors.current.textTertiary)
    }
}

private class Storage(val total: Long, val free: Long)

private fun deviceStorage(): Storage? = runCatching {
    val stat = StatFs(Environment.getExternalStorageDirectory().path)
    Storage(stat.totalBytes, stat.availableBytes).takeIf { it.total > 0 }
}.getOrNull()

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GridItem(item: LibraryItemEntity, onClick: () -> Unit, onLongClick: () -> Unit) {
    val colors = DDThemeColors.current
    val view = LocalView.current
    val cat = fileCategoryOf(item.category)
    Column(
        Modifier.fillMaxWidth().clip(DDShapes.card).background(colors.surface).border(1.dp, colors.cardBorder, DDShapes.card)
            .combinedClickable(
                onClick = { view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); onClick() },
                onLongClick = { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); onLongClick() },
            )
            .padding(14.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(cat.tint.copy(alpha = 0.28f), cat.tint.copy(alpha = 0.08f)))),
            contentAlignment = Alignment.Center,
        ) { IconTile(cat.icon, cat.tint, size = 44.dp, corner = 13.dp) }
        Spacer(Modifier.height(12.dp))
        Text(item.name, style = MaterialTheme.typography.titleSmall, color = colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(FileUtils.formatSize(item.size), style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
            if (item.format.isNotBlank()) Pill(item.format.uppercase(), cat.tint)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ListItemRow(item: LibraryItemEntity, onClick: () -> Unit, onLongClick: () -> Unit) {
    val colors = DDThemeColors.current
    val view = LocalView.current
    val cat = fileCategoryOf(item.category)
    Row(
        Modifier.fillMaxWidth()
            .combinedClickable(
                onClick = { view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); onClick() },
                onLongClick = { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); onLongClick() },
            )
            .padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(cat.icon, cat.tint, size = 44.dp, corner = 13.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(item.name, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${FileUtils.formatSize(item.size)} · ${FileUtils.formatDate(item.downloadedAt)}" + if (item.format.isNotBlank()) " · ${item.format.uppercase()}" else "",
                style = MaterialTheme.typography.bodySmall, color = colors.textTertiary, maxLines = 1,
            )
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = colors.textTertiary, modifier = Modifier.size(22.dp))
    }
}

private fun openFile(context: Context, item: LibraryItemEntity) {
    val file = File(item.filePath)
    if (!file.exists()) {
        Toast.makeText(context, "File not found. It may have been moved or deleted.", Toast.LENGTH_SHORT).show()
        return
    }
    try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, item.mimeType.ifEmpty { FileUtils.getMimeType(file.name) })
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            val any = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "*/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(Intent.createChooser(any, "Open ${item.name}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    } catch (e: Exception) {
        Toast.makeText(context, "Couldn't open this file", Toast.LENGTH_SHORT).show()
    }
}
