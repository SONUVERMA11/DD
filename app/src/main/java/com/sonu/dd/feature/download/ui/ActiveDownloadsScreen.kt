package com.sonu.dd.feature.download.ui

import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonu.dd.core.domain.model.DownloadState
import com.sonu.dd.core.domain.model.DownloadStatus
import com.sonu.dd.core.ui.theme.DDThemeColors
import com.sonu.dd.core.util.FileUtils
import com.sonu.dd.feature.download.ui.components.SpeedometerWidget
import java.io.File

@Composable
fun ActiveDownloadsScreen(
    modifier: Modifier = Modifier,
    viewModel: DownloadViewModel = hiltViewModel(),
) {
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val networkAllowed by viewModel.networkAllowed.collectAsStateWithLifecycle()
    val colors = DDThemeColors.current
    val snackbar = remember { SnackbarHostState() }
    var showAdd by remember { mutableStateOf(false) }
    var removeTarget by remember { mutableStateOf<DownloadState?>(null) }
    var expandedId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { viewModel.messages.collect { snackbar.showSnackbar(it) } }

    val active = downloads.filter { !it.status.isFinished }
    val finished = downloads.filter { it.status.isFinished }

    Scaffold(
        modifier = modifier,
        containerColor = colors.materialScheme.background,
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = 80.dp)) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text("Add") },
                containerColor = colors.accent,
                contentColor = colors.onAccent,
                modifier = Modifier.padding(bottom = 80.dp),
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(start = 8.dp, top = 16.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Downloads", style = MaterialTheme.typography.displaySmall, color = colors.materialScheme.onBackground, fontWeight = FontWeight.Bold)
                        Text(
                            if (stats.activeCount > 0) "${stats.activeCount} active · ${stats.dhtNodes} DHT nodes" else "${downloads.size} total",
                            style = MaterialTheme.typography.bodySmall, color = colors.accent,
                        )
                    }
                    if (active.any { it.status.isActive }) {
                        TextButton(onClick = viewModel::pauseAll) { Text("Pause all", color = colors.accent) }
                    }
                    if (active.any { it.status == DownloadStatus.PAUSED || it.status == DownloadStatus.FAILED }) {
                        TextButton(onClick = viewModel::resumeAll) { Text("Resume all", color = colors.success) }
                    }
                }
            }

            if (!networkAllowed) item {
                Banner("Paused: Wi-Fi only is on and you're on mobile data. Change it in Settings.", colors.warning)
            }

            item {
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                        .background(Brush.verticalGradient(listOf(colors.materialScheme.surface, colors.materialScheme.surface.copy(alpha = 0.5f))))
                        .padding(20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        SpeedometerWidget(speedBytesPerSec = stats.downloadSpeed, peakSpeedBytesPerSec = stats.peakSpeed)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            StatPill(Icons.Default.ArrowDownward, FileUtils.formatSpeed(stats.downloadSpeed), colors.accent)
                            StatPill(Icons.Default.ArrowUpward, FileUtils.formatSpeed(stats.uploadSpeed), colors.success)
                        }
                    }
                }
            }

            if (active.isNotEmpty()) item { SectionTitle("Active (${active.size})") }
            items(active, key = { it.id }) { dl ->
                DownloadCard(
                    download = dl,
                    expanded = expandedId == dl.id,
                    onToggleExpand = { expandedId = if (expandedId == dl.id) null else dl.id },
                    viewModel = viewModel,
                    onRemove = { removeTarget = dl },
                    modifier = Modifier.animateItem(),
                )
            }

            if (finished.isNotEmpty()) item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("Completed (${finished.size})", Modifier.weight(1f))
                    TextButton(onClick = viewModel::clearFinished) { Text("Clear list", color = colors.textSecondary) }
                }
            }
            items(finished, key = { it.id }) { dl ->
                DownloadCard(
                    download = dl,
                    expanded = expandedId == dl.id,
                    onToggleExpand = { expandedId = if (expandedId == dl.id) null else dl.id },
                    viewModel = viewModel,
                    onRemove = { removeTarget = dl },
                    modifier = Modifier.animateItem(),
                )
            }

            if (downloads.isEmpty()) item {
                Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("⚡", style = MaterialTheme.typography.displayLarge)
                        Spacer(Modifier.height(12.dp))
                        Text("Nothing downloading yet", style = MaterialTheme.typography.titleMedium, color = colors.textSecondary)
                        Text("Search for something, or tap Add to paste a magnet link", style = MaterialTheme.typography.bodySmall, color = colors.textTertiary)
                    }
                }
            }
            item { Spacer(Modifier.height(160.dp)) }
        }
    }

    if (showAdd) AddTorrentDialog(
        onDismiss = { showAdd = false },
        onAddLink = { viewModel.addLink(it); showAdd = false },
        onAddFile = { viewModel.addTorrentFile(it); showAdd = false },
    )

    removeTarget?.let { target ->
        var deleteFiles by remember(target.id) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            title = { Text("Remove download?") },
            text = {
                Column {
                    Text(target.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.clickable { deleteFiles = !deleteFiles }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = deleteFiles, onCheckedChange = { deleteFiles = it })
                        Text("Also delete downloaded files")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.remove(target.id, deleteFiles); removeTarget = null }) {
                    Text("Remove", color = colors.materialScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { removeTarget = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    val colors = DDThemeColors.current
    Text(
        text, style = MaterialTheme.typography.titleMedium, color = colors.materialScheme.onBackground,
        fontWeight = FontWeight.SemiBold, modifier = modifier.padding(top = 8.dp, start = 4.dp),
    )
}

@Composable
private fun Banner(text: String, color: Color) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.12f)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.WifiOff, null, tint = color)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = color)
    }
}

@Composable
private fun StatPill(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = color, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = color, fontWeight = FontWeight.SemiBold)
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
    val progress by animateFloatAsState(download.progress.coerceIn(0f, 1f), tween(400), label = "progress")
    val statusColor = when (download.status) {
        DownloadStatus.DOWNLOADING -> colors.accent
        DownloadStatus.METADATA, DownloadStatus.CHECKING, DownloadStatus.QUEUED -> colors.accentVariant
        DownloadStatus.PAUSED -> colors.warning
        DownloadStatus.COMPLETED, DownloadStatus.SEEDING -> colors.success
        DownloadStatus.FAILED -> colors.materialScheme.error
        else -> colors.textTertiary
    }
    val emoji = when {
        download.status.isFinished -> "✅"
        download.status == DownloadStatus.FAILED -> "⚠️"
        download.status == DownloadStatus.PAUSED -> "⏸️"
        download.status == DownloadStatus.METADATA -> "🔍"
        else -> "⬇️"
    }

    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.materialScheme.surface)
            .border(1.dp, colors.cardBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onToggleExpand).padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(statusColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) { Text(emoji, style = MaterialTheme.typography.titleMedium) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    download.name, style = MaterialTheme.typography.titleSmall, color = colors.materialScheme.onSurface,
                    fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    buildString {
                        append(download.status.displayName)
                        if (download.sequential && !download.status.isFinished) append(" · in order")
                    },
                    style = MaterialTheme.typography.labelSmall, color = statusColor,
                )
            }
            when {
                download.status.isActive -> IconButton(onClick = { viewModel.pause(download.id) }) {
                    Icon(Icons.Default.Pause, "Pause", tint = colors.textSecondary)
                }
                download.status == DownloadStatus.PAUSED || download.status == DownloadStatus.FAILED ->
                    IconButton(onClick = { viewModel.resume(download.id) }) {
                        Icon(Icons.Default.PlayArrow, "Resume", tint = colors.accent)
                    }
                download.status.isFinished -> IconButton(onClick = { openFile(context, download) }) {
                    Icon(Icons.Default.OpenInNew, "Open", tint = colors.success)
                }
            }
        }

        if (!download.status.isFinished) {
            Spacer(Modifier.height(10.dp))
            if (download.status == DownloadStatus.METADATA && download.totalSize <= 0) {
                LinearProgressIndicator(
                    Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = statusColor, trackColor = colors.materialScheme.surfaceVariant, strokeCap = StrokeCap.Round,
                )
            } else {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = statusColor, trackColor = colors.materialScheme.surfaceVariant, strokeCap = StrokeCap.Round,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            if (download.status == DownloadStatus.DOWNLOADING) {
                Text("↓ ${FileUtils.formatSpeed(download.downloadSpeed)}", style = MaterialTheme.typography.labelMedium, color = colors.accent, fontWeight = FontWeight.SemiBold)
                Text("ETA ${FileUtils.formatEta(download.eta)}", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
            }
            if (!download.status.isFinished) {
                Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = colors.materialScheme.onSurface, fontWeight = FontWeight.SemiBold)
            }
            Text(
                if (download.status.isFinished) FileUtils.formatSize(download.totalSize)
                else "${FileUtils.formatSize(download.downloadedSize)} / ${if (download.totalSize > 0) FileUtils.formatSize(download.totalSize) else "?"}",
                style = MaterialTheme.typography.labelSmall, color = colors.textTertiary,
            )
        }
        if (!download.status.isFinished && (download.status.isActive || download.peers > 0)) {
            Text(
                "${download.seeds} seeds · ${download.peers} peers · ${download.connections} connections" +
                    if (download.uploadSpeed > 0) " · ↑ ${FileUtils.formatSpeed(download.uploadSpeed)}" else "",
                style = MaterialTheme.typography.labelSmall, color = colors.textTertiary,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        download.error?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, color = colors.materialScheme.error, modifier = Modifier.padding(top = 4.dp))
        }

        AnimatedVisibility(expanded) {
            Column(Modifier.padding(top = 10.dp)) {
                HorizontalDivider(color = colors.cardBorder)
                Spacer(Modifier.height(8.dp))
                if (!download.status.isFinished) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Download in order", style = MaterialTheme.typography.bodyMedium, color = colors.materialScheme.onSurface)
                            Text("Lets you play a video while it downloads", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                        }
                        Switch(checked = download.sequential, onCheckedChange = { viewModel.setSequential(download.id, it) })
                    }
                    Spacer(Modifier.height(4.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (!download.status.isFinished) {
                        OutlinedButton(onClick = { viewModel.boost(download.id) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Bolt, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Find peers")
                        }
                    }
                    if (download.filePath.isNotBlank() && (download.status.isFinished || download.sequential)) {
                        OutlinedButton(onClick = { openFile(context, download) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.PlayArrow, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Open")
                        }
                    }
                    if (download.magnetUri.isNotBlank()) {
                        IconButton(onClick = { shareText(context, download.magnetUri) }) {
                            Icon(Icons.Default.Share, "Share magnet", tint = colors.textSecondary)
                        }
                    }
                    IconButton(onClick = onRemove) {
                        Icon(Icons.Default.Delete, "Remove", tint = colors.materialScheme.error)
                    }
                }
                if (download.files.size > 1) {
                    Spacer(Modifier.height(6.dp))
                    Text("${download.files.size} files", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                    download.files.take(8).forEach {
                        Text("• ${it.substringAfterLast('/')}", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (download.files.size > 8) Text("…and ${download.files.size - 8} more", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                }
            }
        }
    }
}

@Composable
private fun AddTorrentDialog(
    onDismiss: () -> Unit,
    onAddLink: (String) -> Unit,
    onAddFile: (android.net.Uri) -> Unit,
) {
    val context = LocalContext.current
    var text by remember {
        val clip = (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
            ?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString().orEmpty()
        mutableStateOf(if (clip.startsWith("magnet:", true)) clip else "")
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onAddFile(uri)
    }
    val valid = text.trim().let { it.startsWith("magnet:", true) || it.startsWith("http", true) || it.matches(Regex("(?i)[0-9a-f]{40}")) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add torrent") },
        text = {
            Column {
                OutlinedTextField(
                    value = text, onValueChange = { text = it },
                    label = { Text("Magnet link, .torrent URL or info-hash") },
                    modifier = Modifier.fillMaxWidth(), maxLines = 4,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { picker.launch(arrayOf("application/x-bittorrent", "application/octet-stream", "*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.FolderOpen, null); Spacer(Modifier.width(8.dp)); Text("Open .torrent file")
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                val t = text.trim()
                onAddLink(if (t.matches(Regex("(?i)[0-9a-f]{40}"))) "magnet:?xt=urn:btih:$t" else t)
            }) { Text("Download") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun openFile(context: Context, download: DownloadState) {
    val file = File(download.filePath)
    if (!file.exists()) {
        android.widget.Toast.makeText(context, "File not found (it may have been moved)", android.widget.Toast.LENGTH_SHORT).show()
        return
    }
    try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, FileUtils.getMimeType(file.name))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(Intent.createChooser(intent, "Open with").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        android.widget.Toast.makeText(context, "No app can open this file", android.widget.Toast.LENGTH_SHORT).show()
    } catch (e: IllegalArgumentException) {
        android.widget.Toast.makeText(context, "Can't share this location: ${file.parent}", android.widget.Toast.LENGTH_SHORT).show()
    }
}

private fun shareText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(intent, "Share magnet").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
