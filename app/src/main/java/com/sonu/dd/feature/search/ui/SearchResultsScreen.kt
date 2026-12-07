package com.sonu.dd.feature.search.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.sonu.dd.core.domain.model.TorrentHealth
import com.sonu.dd.core.domain.model.TorrentResult
import com.sonu.dd.core.ui.theme.DDThemeColors
import com.sonu.dd.feature.search.data.SourceStatus
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchResultsScreen(
    query: String,
    onBack: () -> Unit,
    onOpenDownloads: () -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = DDThemeColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    var selected by remember { mutableStateOf<TorrentResult?>(null) }
    var sortMenu by remember { mutableStateOf(false) }

    LaunchedEffect(query) { viewModel.search(query) }

    // Results stream in and get re-ranked. A keyed LazyColumn stays anchored to the item that was
    // first on screen, so better results arriving later would land above the viewport, out of
    // sight. Keep the list pinned to the top until the user drags it themselves.
    var userScrolled by remember(state.searchedQuery) { mutableStateOf(false) }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect {
            if (it is androidx.compose.foundation.interaction.DragInteraction.Start) userScrolled = true
        }
    }
    LaunchedEffect(state.results.firstOrNull()?.dedupKey) {
        if (!userScrolled && state.results.isNotEmpty()) listState.scrollToItem(0)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is SearchEvent.DownloadStarted -> {
                    selected = null
                    val r = snackbar.showSnackbar("Downloading: ${event.name}", actionLabel = "View", withDismissAction = true)
                    if (r == SnackbarResult.ActionPerformed) onOpenDownloads()
                }
                is SearchEvent.Message -> snackbar.showSnackbar(event.text, withDismissAction = true)
            }
        }
    }

    Box(modifier.fillMaxSize().background(colors.materialScheme.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // ── Top bar ─────────────────────────────────────────
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colors.materialScheme.onBackground)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = when {
                            state.isLoading -> "Searching ${state.sources.size} indexes…"
                            state.fromCache -> "${state.results.size} results · cached"
                            else -> "${state.results.size} results"
                        },
                        style = MaterialTheme.typography.labelSmall, color = colors.textTertiary,
                    )
                    Text(
                        "\"$query\"", style = MaterialTheme.typography.titleLarge,
                        color = colors.materialScheme.onBackground, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { viewModel.refresh() }) {
                    Icon(Icons.Default.Refresh, "Refresh", tint = colors.textSecondary)
                }
                Box {
                    IconButton(onClick = { sortMenu = true }) {
                        Icon(Icons.AutoMirrored.Filled.Sort, "Sort", tint = colors.accent)
                    }
                    DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                        SortOption.entries.forEach { opt ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        opt.label,
                                        fontWeight = if (opt == state.filters.sort) FontWeight.Bold else FontWeight.Normal,
                                        color = if (opt == state.filters.sort) colors.accent else colors.materialScheme.onSurface,
                                    )
                                },
                                onClick = { viewModel.setSort(opt); sortMenu = false; scope.launch { listState.scrollToItem(0) } },
                            )
                        }
                    }
                }
            }

            // ── Live source progress ────────────────────────────
            if (state.sources.isNotEmpty()) {
                val total = state.sources.size
                val finished = state.sources.count { it.state != SourceStatus.State.RUNNING }
                AnimatedVisibility(state.isLoading) {
                    LinearProgressIndicator(
                        progress = { if (total == 0) 0f else finished / total.toFloat() },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(3.dp).clip(RoundedCornerShape(2.dp)),
                        color = colors.accent, trackColor = colors.materialScheme.surfaceVariant,
                    )
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(state.sources, key = { it.source.name }) { SourceChip(it) }
                }
            }

            // ── Filters ─────────────────────────────────────────
            if (state.allResults.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item {
                        FilterPill("Seeds ≥ 5", state.filters.minSeeds >= 5) {
                            viewModel.setMinSeeds(if (state.filters.minSeeds >= 5) 0 else 5)
                        }
                    }
                    items(state.availableCategories, key = { "c" + it.name }) { cat ->
                        FilterPill("${cat.emoji} ${cat.displayName}", cat in state.filters.categories) { viewModel.toggleCategory(cat) }
                    }
                    items(state.availableQualities.take(6), key = { "q$it" }) { q ->
                        FilterPill(q, state.filters.quality == q) { viewModel.setQuality(if (state.filters.quality == q) null else q) }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }

            // ── Content ─────────────────────────────────────────
            when {
                state.results.isEmpty() && state.isLoading -> LazyColumn(
                    contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
                ) { items(6) { ShimmerCard() } }

                state.results.isEmpty() && state.error != null -> EmptyState(
                    "⚠️", "Search failed", state.error ?: "", "Retry",
                ) { viewModel.refresh() }

                state.results.isEmpty() && state.hasSearched && !state.isLoading -> EmptyState(
                    "🔍", if (state.allResults.isEmpty()) "No results" else "Nothing matches your filters",
                    if (state.allResults.isEmpty()) "Try other keywords, or add a Jackett/Prowlarr server in Settings for hundreds more indexes."
                    else "Clear the filters to see all ${state.allResults.size} results.",
                    if (state.allResults.isEmpty()) "Try again" else "Clear filters",
                ) { if (state.allResults.isEmpty()) viewModel.refresh() else viewModel.clearFilters() }

                else -> LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.results, key = { it.dedupKey }) { result ->
                        TorrentResultCard(
                            result = result,
                            resolving = state.resolvingKey == result.dedupKey,
                            onClick = { selected = result },
                            onQuickDownload = { viewModel.download(result) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }

        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp))
    }

    // ── Detail sheet ────────────────────────────────────────
    selected?.let { result ->
        ModalBottomSheet(
            onDismissRequest = { selected = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.materialScheme.surface,
        ) {
            ResultDetailSheet(
                result = result,
                resolving = state.resolvingKey == result.dedupKey,
                onDownload = { seq -> viewModel.download(result, seq) },
                onCopy = {
                    scope.launch {
                        val magnet = viewModel.magnetFor(result)
                        if (magnet == null) Toast.makeText(context, "No magnet available", Toast.LENGTH_SHORT).show()
                        else {
                            context.copyToClipboard(magnet)
                            Toast.makeText(context, "Magnet copied", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onShare = {
                    scope.launch {
                        viewModel.magnetFor(result)?.let { magnet ->
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_SUBJECT, result.name).putExtra(Intent.EXTRA_TEXT, magnet)
                            context.startActivity(Intent.createChooser(send, "Share magnet"))
                        }
                    }
                },
            )
        }
    }
}

private fun Context.copyToClipboard(text: String) {
    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("magnet", text))
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// Pieces
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Composable
private fun SourceChip(status: SourceStatus) {
    val colors = DDThemeColors.current
    val (icon, tint, label) = when (status.state) {
        SourceStatus.State.RUNNING -> Triple(null, colors.textTertiary, status.source.displayName)
        SourceStatus.State.DONE -> Triple(Icons.Default.CheckCircle, colors.success, "${status.source.displayName} ${status.count}")
        SourceStatus.State.FAILED -> Triple(Icons.Default.ErrorOutline, colors.materialScheme.error, status.source.displayName)
        SourceStatus.State.TIMEOUT -> Triple(Icons.Default.Timer, colors.warning, status.source.displayName)
    }
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(colors.materialScheme.surface)
            .border(1.dp, colors.cardBorder, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon == null) CircularProgressIndicator(Modifier.size(11.dp), strokeWidth = 1.5.dp, color = colors.accent)
        else Icon(icon, null, tint = tint, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (icon == null) colors.textTertiary else colors.textSecondary)
    }
}

@Composable
private fun FilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = DDThemeColors.current
    Box(
        Modifier.clip(RoundedCornerShape(50))
            .background(if (selected) colors.accent else colors.materialScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(
            label, style = MaterialTheme.typography.labelMedium,
            color = if (selected) colors.onAccent else colors.materialScheme.onSurface,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

@Composable
private fun TorrentResultCard(
    result: TorrentResult,
    resolving: Boolean,
    onClick: () -> Unit,
    onQuickDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DDThemeColors.current
    val health = TorrentHealth.from(result.seeds, result.leeches)
    val healthColor = when (health) {
        TorrentHealth.HEALTHY -> colors.success
        TorrentHealth.OK -> colors.warning
        TorrentHealth.DEAD -> colors.materialScheme.error
    }
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(colors.materialScheme.surface)
            .clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (result.thumbnailUrl != null) {
            AsyncImage(
                model = result.thumbnailUrl, contentDescription = null,
                modifier = Modifier.size(width = 54.dp, height = 78.dp).clip(RoundedCornerShape(10.dp)),
                contentScale = ContentScale.Crop,
            )
            Spacer(Modifier.width(12.dp))
        } else {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(healthColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) { Text(result.category.emoji, style = MaterialTheme.typography.titleMedium) }
            Spacer(Modifier.width(12.dp))
        }

        Column(Modifier.weight(1f)) {
            Text(
                result.name, style = MaterialTheme.typography.titleSmall, color = colors.materialScheme.onSurface,
                fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Stat(Icons.Default.SdStorage, result.sizeFormatted.ifBlank { "?" }, colors.textSecondary)
                Stat(Icons.Default.Upload, "${result.seeds}", healthColor)
                Stat(Icons.Default.Download, "${result.leeches}", colors.textTertiary)
                if (result.quality.isNotBlank()) Tag(result.quality, colors.accent)
            }
            Spacer(Modifier.height(5.dp))
            Text(
                buildString {
                    append(result.foundOn.take(3).joinToString(" · ").ifBlank { result.source.displayName })
                    if (result.foundOn.size > 3) append(" +${result.foundOn.size - 3}")
                    if (result.uploadDate.isNotBlank()) append("  •  ${result.uploadDate.take(10)}")
                },
                style = MaterialTheme.typography.labelSmall, color = colors.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.width(8.dp))
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(colors.accent.copy(alpha = 0.14f))
                .clickable(enabled = !resolving, onClick = onQuickDownload),
            contentAlignment = Alignment.Center,
        ) {
            if (resolving) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = colors.accent)
            else Icon(Icons.Default.Download, "Download", tint = colors.accent, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun Stat(icon: ImageVector, text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(icon, null, tint = color, modifier = Modifier.size(13.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

@Composable
private fun Tag(text: String, color: Color) {
    Box(Modifier.clip(RoundedCornerShape(6.dp)).background(color.copy(alpha = 0.15f)).padding(horizontal = 6.dp, vertical = 2.dp)) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResultDetailSheet(
    result: TorrentResult,
    resolving: Boolean,
    onDownload: (sequential: Boolean) -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
) {
    val colors = DDThemeColors.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp).animateContentSize()) {
        Row(verticalAlignment = Alignment.Top) {
            if (result.thumbnailUrl != null) {
                AsyncImage(
                    result.thumbnailUrl, null,
                    Modifier.size(width = 80.dp, height = 116.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop,
                )
                Spacer(Modifier.width(14.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(result.name, style = MaterialTheme.typography.titleMedium, color = colors.materialScheme.onSurface, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("${result.category.emoji} ${result.category.displayName}", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Metric("Size", result.sizeFormatted.ifBlank { "?" })
            Metric("Seeders", "${result.seeds}")
            Metric("Leechers", "${result.leeches}")
            if (result.quality.isNotBlank()) Metric("Quality", result.quality)
        }
        Spacer(Modifier.height(16.dp))
        Text("Found on", style = MaterialTheme.typography.labelMedium, color = colors.textTertiary)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            result.foundOn.ifEmpty { listOf(result.source.displayName) }.forEach { Tag(it, colors.textSecondary) }
        }
        if (result.uploadDate.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text("Uploaded ${result.uploadDate}", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
        }
        Spacer(Modifier.height(22.dp))

        Button(
            onClick = { onDownload(false) }, enabled = !resolving,
            modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
        ) {
            if (resolving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = colors.onAccent)
            else {
                Icon(Icons.Default.Download, null)
                Spacer(Modifier.width(8.dp))
                Text("Download", fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = { onDownload(true) }, enabled = !resolving,
            modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(16.dp),
        ) {
            Icon(Icons.Default.PlayCircle, null, tint = colors.accent)
            Spacer(Modifier.width(8.dp))
            Text("Download in order (watch while downloading)", color = colors.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onCopy, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Default.ContentCopy, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Copy magnet")
            }
            OutlinedButton(onClick = onShare, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Default.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Share")
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: String) {
    val colors = DDThemeColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = colors.materialScheme.onSurface, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
    }
}

@Composable
private fun EmptyState(emoji: String, title: String, body: String, action: String, onAction: () -> Unit) {
    val colors = DDThemeColors.current
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(emoji, style = MaterialTheme.typography.displayMedium)
            Spacer(Modifier.height(14.dp))
            Text(title, style = MaterialTheme.typography.headlineSmall, color = colors.materialScheme.onBackground)
            Spacer(Modifier.height(8.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            Spacer(Modifier.height(22.dp))
            Button(
                onClick = onAction, shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
            ) { Text(action, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun ShimmerCard() {
    val colors = DDThemeColors.current
    val transition = rememberInfiniteTransition(label = "shimmer")
    val x by transition.animateFloat(
        0f, 1200f, infiniteRepeatable(tween(1100), RepeatMode.Restart), label = "shimmerX",
    )
    val brush = Brush.linearGradient(
        listOf(
            colors.materialScheme.surface,
            colors.materialScheme.surfaceVariant.copy(alpha = 0.6f),
            colors.materialScheme.surface,
        ),
        start = Offset(x - 400f, 0f), end = Offset(x, 0f),
    )
    Box(Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(18.dp)).background(brush))
}
