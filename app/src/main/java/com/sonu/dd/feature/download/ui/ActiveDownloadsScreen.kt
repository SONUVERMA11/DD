package com.sonu.dd.feature.download.ui

import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonu.dd.core.domain.model.DownloadState
import com.sonu.dd.core.domain.model.DownloadStatus
import com.sonu.dd.core.ui.components.DDCard
import com.sonu.dd.core.ui.components.EmptyState
import com.sonu.dd.core.ui.components.GradientCard
import com.sonu.dd.core.ui.components.GroupDivider
import com.sonu.dd.core.ui.components.LargeTitle
import com.sonu.dd.core.ui.components.Pill
import com.sonu.dd.core.ui.components.PrimaryButton
import com.sonu.dd.core.ui.components.ProgressRing
import com.sonu.dd.core.ui.components.SecondaryButton
import com.sonu.dd.core.ui.components.SectionLabel
import com.sonu.dd.core.ui.components.SoftIconButton
import com.sonu.dd.core.ui.components.ToggleRow
import com.sonu.dd.core.ui.components.pressable
import com.sonu.dd.core.ui.theme.DDShapes
import com.sonu.dd.core.ui.theme.DDThemeColors
import com.sonu.dd.core.util.FileUtils
import com.sonu.dd.feature.download.ui.components.SpeedGraph
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveDownloadsScreen(
    modifier: Modifier = Modifier,
    viewModel: DownloadViewModel = hiltViewModel(),
) {
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val history by viewModel.speedHistory.collectAsStateWithLifecycle()
    val networkAllowed by viewModel.networkAllowed.collectAsStateWithLifecycle()
    val colors = DDThemeColors.current
    val snackbar = remember { SnackbarHostState() }
    var showAdd by remember { mutableStateOf(false) }
    var removeTarget by remember { mutableStateOf<DownloadState?>(null) }
    var expandedId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { viewModel.messages.collect { snackbar.showSnackbar(it, withDismissAction = true) } }

    val active = downloads.filter { !it.status.isFinished }
    val finished = downloads.filter { it.status.isFinished }
    val canPause = active.any { it.status.isActive }
    val canResume = active.any { it.status == DownloadStatus.PAUSED || it.status == DownloadStatus.FAILED }

    Box(modifier.fillMaxSize().background(colors.background)) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 130.dp)) {
            item {
                LargeTitle(
                    "Downloads",
                    subtitle = when {
                        stats.activeCount > 0 -> "${stats.activeCount} active · ${stats.dhtNodes} DHT nodes"
                        downloads.isEmpty() -> "Nothing in the queue"
                        else -> "${downloads.size} in list · ${finished.size} finished"
                    },
                ) {
                    SoftIconButton(Icons.Rounded.Add, "Add torrent", { showAdd = true }, size = 40.dp)
                }
            }

            if (!networkAllowed) item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(DDShapes.button)
                        .background(colors.warning.copy(alpha = 0.14f)).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.WifiOff, null, tint = colors.warning)
                    Spacer(Modifier.width(10.dp))
                    Text("Paused on mobile data. Wi-Fi only is on in Settings.", style = MaterialTheme.typography.bodySmall, color = colors.warning)
                }
            }

            // ── Speed hero ──────────────────────────────────
            item {
                GradientCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Column(Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Text("DOWNLOAD SPEED", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                                Spacer(Modifier.height(2.dp))
                                SpeedText(stats.downloadSpeed)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Pill(FileUtils.formatSpeed(stats.uploadSpeed), colors.success, icon = Icons.Rounded.ArrowUpward)
                                Spacer(Modifier.height(6.dp))
                                Pill("peak ${FileUtils.formatSpeed(stats.peakSpeed)}", colors.textSecondary)
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        SpeedGraph(history, Modifier.fillMaxWidth().height(76.dp))
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("last 60 s", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                            Text("${stats.activeCount} active · ${active.sumOf { it.peers }} peers", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                        }
                    }
                }
            }

            if (canPause || canResume) item {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (canPause) SecondaryButton("Pause all", viewModel::pauseAll, Modifier.weight(1f), icon = Icons.Rounded.Pause, tint = colors.textSecondary)
                    if (canResume) SecondaryButton("Resume all", viewModel::resumeAll, Modifier.weight(1f), icon = Icons.Rounded.PlayArrow, tint = colors.success)
                }
            }

            // ── Active ──────────────────────────────────────
            if (active.isNotEmpty()) item { SectionLabel("Active · ${active.size}") }
            items(active, key = { it.id }) { dl ->
                DownloadCard(
                    download = dl,
                    expanded = expandedId == dl.id,
                    onToggleExpand = { expandedId = if (expandedId == dl.id) null else dl.id },
                    viewModel = viewModel,
                    onRemove = { removeTarget = dl },
                    modifier = Modifier.animateItem().padding(horizontal = 16.dp, vertical = 5.dp),
                )
            }

            // ── Completed ───────────────────────────────────
            if (finished.isNotEmpty()) item {
                SectionLabel("Completed · ${finished.size}") {
                    Text(
                        "Clear list", style = MaterialTheme.typography.labelMedium, color = colors.accent,
                        modifier = Modifier.pressable { viewModel.clearFinished() },
                    )
                }
            }
            items(finished, key = { it.id }) { dl ->
                DownloadCard(
                    download = dl,
                    expanded = expandedId == dl.id,
                    onToggleExpand = { expandedId = if (expandedId == dl.id) null else dl.id },
                    viewModel = viewModel,
                    onRemove = { removeTarget = dl },
                    modifier = Modifier.animateItem().padding(horizontal = 16.dp, vertical = 5.dp),
                )
            }

            if (downloads.isEmpty()) item {
                EmptyState(
                    Icons.Rounded.CloudDownload, "Nothing downloading yet",
                    "Search for something, or paste a magnet link, an info-hash or a .torrent URL.",
                    action = "Add a link", onAction = { showAdd = true },
                )
            }
        }

        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp, start = 16.dp, end = 16.dp))
    }

    if (showAdd) AddTorrentSheet(
        onDismiss = { showAdd = false },
        onAddLink = { viewModel.addLink(it); showAdd = false },
        onAddFile = { viewModel.addTorrentFile(it); showAdd = false },
    )

    removeTarget?.let { target ->
        var deleteFiles by remember(target.id) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            containerColor = colors.surfaceElevated, shape = DDShapes.card,
            titleContentColor = colors.onSurface, textContentColor = colors.textSecondary,
            title = { Text("Remove download?") },
            text = {
                Column {
                    Text(target.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.pressable(haptic = false) { deleteFiles = !deleteFiles }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = deleteFiles, onCheckedChange = { deleteFiles = it },
                            colors = CheckboxDefaults.colors(checkedColor = colors.error, uncheckedColor = colors.textTertiary),
                        )
                        Text("Also delete the downloaded files", color = colors.onSurface)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.remove(target.id, deleteFiles); removeTarget = null }) {
                    Text("Remove", color = colors.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { removeTarget = null }) { Text("Cancel", color = colors.accent) } },
        )
    }
}

@Composable
private fun SpeedText(bytesPerSec: Long) {
    val colors = DDThemeColors.current
    val formatted = FileUtils.formatSpeed(bytesPerSec) // e.g. "1.2 MB/s"
    val number = formatted.substringBefore(' ')
    val unit = formatted.substringAfter(' ', "")
    Row(verticalAlignment = Alignment.Bottom) {
        Text(number, style = MaterialTheme.typography.displayMedium, color = colors.onSurface)
        Spacer(Modifier.width(6.dp))
        Text(unit, style = MaterialTheme.typography.titleMedium, color = colors.textSecondary, modifier = Modifier.padding(bottom = 7.dp))
    }
}

@Composable
private fun DownloadCard(
    download: DownloadState,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    viewModel: DownloadViewModel,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DDThemeColors.current
    val context = LocalContext.current
    val statusColor = when (download.status) {
        DownloadStatus.DOWNLOADING -> colors.accent
        DownloadStatus.METADATA, DownloadStatus.CHECKING, DownloadStatus.QUEUED, DownloadStatus.CONVERTING -> colors.accentSecondary
        DownloadStatus.PAUSED -> colors.warning
        DownloadStatus.COMPLETED, DownloadStatus.SEEDING -> colors.success
        DownloadStatus.FAILED -> colors.error
    }
    val progress = download.progress.coerceIn(0f, 1f)
    val indeterminate = (download.status == DownloadStatus.METADATA || download.status == DownloadStatus.CHECKING) && download.totalSize <= 0

    DDCard(modifier.fillMaxWidth(), onClick = onToggleExpand) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProgressRing(progress, size = 50.dp, stroke = 4.dp, color = statusColor, indeterminate = indeterminate) {
                    if (download.status.isFinished) Icon(Icons.Rounded.Check, null, tint = statusColor, modifier = Modifier.size(20.dp))
                    else Text("${(progress * 100).toInt()}", style = MaterialTheme.typography.labelMedium, color = colors.onSurface, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        download.name, style = MaterialTheme.typography.titleSmall, color = colors.onSurface,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(5.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Pill(download.status.displayName, statusColor)
                        if (download.sequential && !download.status.isFinished) Pill("In order", colors.textSecondary)
                    }
                }
                Spacer(Modifier.width(8.dp))
                when {
                    download.status.isActive -> SoftIconButton(Icons.Rounded.Pause, "Pause", { viewModel.pause(download.id) }, tint = colors.textSecondary)
                    download.status == DownloadStatus.PAUSED || download.status == DownloadStatus.FAILED ->
                        SoftIconButton(Icons.Rounded.PlayArrow, "Resume", { viewModel.resume(download.id) })
                    download.status.isFinished -> SoftIconButton(Icons.Rounded.OpenInNew, "Open", { openFile(context, download) }, tint = colors.success)
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (download.status.isFinished) FileUtils.formatSize(download.totalSize)
                    else "${FileUtils.formatSize(download.downloadedSize)} of ${if (download.totalSize > 0) FileUtils.formatSize(download.totalSize) else "?"}",
                    style = MaterialTheme.typography.labelSmall, color = colors.textTertiary,
                )
                if (download.status == DownloadStatus.DOWNLOADING) {
                    Text(
                        "${FileUtils.formatSpeed(download.downloadSpeed)} · ${FileUtils.formatEta(download.eta)} left",
                        style = MaterialTheme.typography.labelMedium, color = colors.accent, fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            if (!download.status.isFinished && (download.status.isActive || download.peers > 0)) {
                Text(
                    "${download.seeds} seeds · ${download.peers} peers · ${download.connections} connections" +
                        if (download.uploadSpeed > 0) " · ↑ ${FileUtils.formatSpeed(download.uploadSpeed)}" else "",
                    style = MaterialTheme.typography.labelSmall, color = colors.textTertiary, modifier = Modifier.padding(top = 3.dp),
                )
            }
            download.error?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = colors.error, modifier = Modifier.padding(top = 6.dp))
            }
        }

        AnimatedVisibility(expanded) {
            Column {
                GroupDivider(indent = 0.dp)
                if (!download.status.isFinished) {
                    ToggleRow(
                        "Download in order", "Lets you play a video while it downloads",
                        checked = download.sequential, onCheckedChange = { viewModel.setSequential(download.id, it) },
                        divider = false,
                    )
                }
                Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp, top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (!download.status.isFinished) {
                        SecondaryButton("Find peers", { viewModel.boost(download.id) }, Modifier.weight(1f), icon = Icons.Rounded.Bolt)
                    }
                    if (download.filePath.isNotBlank() && (download.status.isFinished || download.sequential)) {
                        SecondaryButton("Open", { openFile(context, download) }, Modifier.weight(1f), icon = Icons.Rounded.PlayArrow, tint = colors.success)
                    }
                    if (download.magnetUri.isNotBlank()) {
                        SoftIconButton(Icons.Rounded.Share, "Share magnet", { shareText(context, download.magnetUri) }, tint = colors.textSecondary, size = 44.dp)
                    }
                    SoftIconButton(Icons.Rounded.Delete, "Remove", onRemove, tint = colors.error, size = 44.dp)
                }
                if (download.files.size > 1) {
                    Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
                        Text("${download.files.size} files", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                        Spacer(Modifier.height(4.dp))
                        download.files.take(8).forEach {
                            Text(it.substringAfterLast('/'), style = MaterialTheme.typography.bodySmall, color = colors.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (download.files.size > 8) Text("and ${download.files.size - 8} more", style = MaterialTheme.typography.bodySmall, color = colors.textTertiary)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTorrentSheet(
    onDismiss: () -> Unit,
    onAddLink: (String) -> Unit,
    onAddFile: (Uri) -> Unit,
) {
    val colors = DDThemeColors.current
    val context = LocalContext.current
    fun clipboard(): String = (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
        ?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()?.trim().orEmpty()

    var text by remember { mutableStateOf(clipboard().takeIf { it.startsWith("magnet:", true) }.orEmpty()) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) onAddFile(uri) }
    val hashRegex = remember { Regex("(?i)[0-9a-f]{40}") }
    val t = text.trim()
    val valid = t.startsWith("magnet:", true) || t.startsWith("http", true) || t.matches(hashRegex)

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.surfaceElevated, shape = DDShapes.sheet) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text("Add torrent", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
            Spacer(Modifier.height(4.dp))
            Text("Paste a magnet link, a 40-character info-hash, or a link to a .torrent file.", style = MaterialTheme.typography.bodySmall, color = colors.textTertiary)
            Spacer(Modifier.height(16.dp))
            Box(
                Modifier.fillMaxWidth().heightIn(min = 92.dp).clip(DDShapes.button).background(colors.surface)
                    .border(1.dp, if (t.isNotEmpty() && !valid) colors.error.copy(alpha = 0.6f) else colors.cardBorder, DDShapes.button)
                    .padding(14.dp),
            ) {
                if (text.isEmpty()) Text("magnet:?xt=urn:btih:…", style = MaterialTheme.typography.bodyMedium, color = colors.textTertiary)
                BasicTextField(
                    value = text, onValueChange = { text = it }, maxLines = 5,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
                    cursorBrush = SolidColor(colors.accent), modifier = Modifier.fillMaxWidth(),
                )
            }
            if (t.isNotEmpty() && !valid) {
                Text("That doesn't look like a magnet link, info-hash or URL.", style = MaterialTheme.typography.bodySmall, color = colors.error, modifier = Modifier.padding(top = 6.dp, start = 4.dp))
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton("Paste", { text = clipboard() }, Modifier.weight(1f), icon = Icons.Rounded.ContentPaste, tint = colors.textSecondary)
                SecondaryButton(
                    ".torrent file", { picker.launch(arrayOf("application/x-bittorrent", "application/octet-stream", "*/*")) },
                    Modifier.weight(1f), icon = Icons.Rounded.FolderOpen, tint = colors.textSecondary,
                )
            }
            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                "Download", { onAddLink(if (t.matches(hashRegex)) "magnet:?xt=urn:btih:$t" else t) },
                Modifier.fillMaxWidth(), enabled = valid, icon = Icons.Rounded.ArrowDownward,
            )
        }
    }
}

private fun openFile(context: Context, download: DownloadState) {
    val file = File(download.filePath)
    if (!file.exists()) {
        Toast.makeText(context, "File not found. It may have been moved or deleted.", Toast.LENGTH_SHORT).show()
        return
    }
    try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, FileUtils.getMimeType(file.name))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(Intent.createChooser(intent, "Open with").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "No app can open this file", Toast.LENGTH_SHORT).show()
    } catch (e: IllegalArgumentException) {
        Toast.makeText(context, "Can't share this location: ${file.parent}", Toast.LENGTH_SHORT).show()
    }
}

private fun shareText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(intent, "Share magnet").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
