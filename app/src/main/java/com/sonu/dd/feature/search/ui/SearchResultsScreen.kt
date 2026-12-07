package com.sonu.dd.feature.search.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.DragInteraction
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.Brush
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
import com.sonu.dd.core.ui.components.DDCard
import com.sonu.dd.core.ui.components.DDChip
import com.sonu.dd.core.ui.components.EmptyState
import com.sonu.dd.core.ui.components.IconTile
import com.sonu.dd.core.ui.components.InsetRow
import com.sonu.dd.core.ui.components.Pill
import com.sonu.dd.core.ui.components.PrimaryButton
import com.sonu.dd.core.ui.components.SecondaryButton
import com.sonu.dd.core.ui.components.ShimmerBox
import com.sonu.dd.core.ui.components.SoftIconButton
import com.sonu.dd.core.ui.components.icon
import com.sonu.dd.core.ui.components.tint
import com.sonu.dd.core.ui.theme.DDShapes
import com.sonu.dd.core.ui.theme.DDThemeColors
import com.sonu.dd.feature.search.data.SourceStatus
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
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
    var showSort by remember { mutableStateOf(false) }

    LaunchedEffect(query) { viewModel.search(query) }

    // Results stream in and get re-ranked. A keyed LazyColumn stays anchored to the item that was
    // first on screen, so better results arriving later would land above the viewport, out of
    // sight. Keep the list pinned to the top until the user drags it themselves.
    var userScrolled by remember(state.searchedQuery) { mutableStateOf(false) }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { if (it is DragInteraction.Start) userScrolled = true }
    }
    LaunchedEffect(state.results.firstOrNull()?.dedupKey) {
        if (!userScrolled && state.results.isNotEmpty()) listState.scrollToItem(0)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is SearchEvent.DownloadStarted -> {
                    selected = null
                    val r = snackbar.showSnackbar("Downloading ${event.name}", actionLabel = "View", withDismissAction = true)
                    if (r == SnackbarResult.ActionPerformed) onOpenDownloads()
                }
                is SearchEvent.Message -> snackbar.showSnackbar(event.text, withDismissAction = true)
            }
        }
    }

    val total = state.sources.size
    val finished = state.sources.count { it.state != SourceStatus.State.RUNNING }

    Box(modifier.fillMaxSize().background(colors.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // ── Top bar ─────────────────────────────────────────
            Row(
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SoftIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack, tint = colors.onBackground, size = 38.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        query, style = MaterialTheme.typography.titleLarge, color = colors.onBackground,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        when {
                            state.isLoading && state.results.isEmpty() -> "Asking $total indexes…"
                            state.isLoading -> "${state.results.size} results · $finished of $total indexes answered"
                            state.fromCache -> "${state.results.size} results · from cache"
                            else -> "${state.results.size} results from $finished indexes"
                        },
                        style = MaterialTheme.typography.labelMedium, color = colors.textTertiary, maxLines = 1,
                    )
                }
                SoftIconButton(Icons.Rounded.Refresh, "Search again", { viewModel.refresh() }, tint = colors.textSecondary, size = 38.dp, loading = state.isLoading && state.results.isNotEmpty())
                Spacer(Modifier.width(8.dp))
                SoftIconButton(Icons.AutoMirrored.Rounded.Sort, "Sort", { showSort = true }, size = 38.dp)
            }

            // ── Live progress ───────────────────────────────────
            AnimatedVisibility(state.isLoading && total > 0) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(colors.surfaceVariant)) {
                    Box(
                        Modifier.fillMaxWidth(if (total == 0) 0f else (finished / total.toFloat()).coerceIn(0.04f, 1f))
                            .height(3.dp).clip(RoundedCornerShape(2.dp))
                            .background(Brush.horizontalGradient(colors.accentGradient)),
                    )
                }
            }
            if (state.sources.isNotEmpty()) {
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
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item {
                        DDChip("Seeds 5+", state.filters.minSeeds >= 5, { viewModel.setMinSeeds(if (state.filters.minSeeds >= 5) 0 else 5) }, Icons.Rounded.ArrowUpward)
                    }
                    items(state.availableCategories, key = { "c" + it.name }) { cat ->
                        DDChip(cat.displayName, cat in state.filters.categories, { viewModel.toggleCategory(cat) }, cat.icon)
                    }
                    items(state.availableQualities.take(6), key = { "q$it" }) { q ->
                        DDChip(q, state.filters.quality == q, { viewModel.setQuality(if (state.filters.quality == q) null else q) })
                    }
                }
                Spacer(Modifier.height(6.dp))
            }

            // ── Content ─────────────────────────────────────────
            when {
                state.results.isEmpty() && state.isLoading -> LazyColumn(
                    contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
                ) { items(7) { ShimmerBox(Modifier.fillMaxWidth().height(96.dp)) } }

                state.results.isEmpty() && state.error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState(Icons.Rounded.WifiOff, "Search failed", state.error ?: "", action = "Retry", onAction = { viewModel.refresh() })
                }

                state.results.isEmpty() && state.hasSearched && !state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (state.allResults.isEmpty()) {
                        EmptyState(
                            Icons.Rounded.SearchOff, "No results",
                            "Try other keywords, or add a Jackett / Prowlarr server in Settings for hundreds more indexes.",
                            action = "Try again", onAction = { viewModel.refresh() },
                        )
                    } else {
                        EmptyState(
                            Icons.Rounded.SearchOff, "Nothing matches your filters",
                            "Clear the filters to see all ${state.allResults.size} results.",
                            action = "Clear filters", onAction = { viewModel.clearFilters() },
                        )
                    }
                }

                else -> LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 40.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.results, key = { it.dedupKey }) { result ->
                        ResultCard(
                            result = result,
                            resolving = state.resolvingKey == result.dedupKey,
                            onClick = { selected = result },
                            onQuickDownload = { viewModel.download(result) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                    item {
                        Text(
                            "Results come from public indexes. Seeds and sizes are as reported by each site.",
                            style = MaterialTheme.typography.bodySmall, color = colors.textTertiary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                        )
                    }
                }
            }
        }

        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp))
    }

    // ── Sort sheet ──────────────────────────────────────────
    if (showSort) {
        ModalBottomSheet(
            onDismissRequest = { showSort = false },
            containerColor = colors.surfaceElevated, shape = DDShapes.sheet,
        ) {
            Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 28.dp)) {
                Text("Sort by", style = MaterialTheme.typography.titleLarge, color = colors.onSurface, modifier = Modifier.padding(start = 4.dp, bottom = 12.dp))
                DDCard(Modifier.fillMaxWidth(), shape = DDShapes.group, color = colors.surface) {
                    SortOption.entries.forEachIndexed { i, opt ->
                        val on = opt == state.filters.sort
                        InsetRow(
                            title = opt.label, titleColor = if (on) colors.accent else null, divider = i < SortOption.entries.lastIndex,
                            onClick = { viewModel.setSort(opt); showSort = false; scope.launch { listState.scrollToItem(0) } },
                            trailing = { if (on) Icon(Icons.Rounded.Check, null, tint = colors.accent, modifier = Modifier.size(20.dp)) else Spacer(Modifier.size(20.dp)) },
                        )
                    }
                }
            }
        }
    }

    // ── Detail sheet ────────────────────────────────────────
    selected?.let { result ->
        ModalBottomSheet(
            onDismissRequest = { selected = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.surfaceElevated, shape = DDShapes.sheet,
        ) {
            ResultDetailSheet(
                result = result,
                resolving = state.resolvingKey == result.dedupKey,
                onDownload = { seq -> viewModel.download(result, seq) },
                onCopy = {
                    scope.launch {
                        val magnet = viewModel.magnetFor(result)
                        if (magnet == null) Toast.makeText(context, "No magnet available for this result", Toast.LENGTH_SHORT).show()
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
        SourceStatus.State.DONE -> Triple(Icons.Rounded.CheckCircle, colors.success, "${status.source.displayName} · ${status.count}")
        SourceStatus.State.FAILED -> Triple(Icons.Rounded.ErrorOutline, colors.error, status.source.displayName)
        SourceStatus.State.TIMEOUT -> Triple(Icons.Rounded.Timer, colors.warning, status.source.displayName)
    }
    Row(
        Modifier.clip(DDShapes.pill).background(colors.surface).border(1.dp, colors.cardBorder, DDShapes.pill)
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
private fun healthColor(result: TorrentResult) = when (TorrentHealth.from(result.seeds, result.leeches)) {
    TorrentHealth.HEALTHY -> DDThemeColors.current.success
    TorrentHealth.OK -> DDThemeColors.current.warning
    TorrentHealth.DEAD -> DDThemeColors.current.error
}

@Composable
private fun ResultCard(
    result: TorrentResult,
    resolving: Boolean,
    onClick: () -> Unit,
    onQuickDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DDThemeColors.current
    val health = healthColor(result)
    DDCard(modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (result.thumbnailUrl != null) {
                AsyncImage(
                    model = result.thumbnailUrl, contentDescription = null,
                    modifier = Modifier.size(width = 52.dp, height = 74.dp).clip(RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Crop,
                )
            } else {
                IconTile(result.category.icon, result.category.tint, size = 44.dp, corner = 13.dp)
            }
            Spacer(Modifier.width(12.dp))

            Column(Modifier.weight(1f)) {
                Text(
                    result.name, style = MaterialTheme.typography.titleSmall, color = colors.onSurface,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(7.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Pill(result.sizeFormatted.ifBlank { "? size" }, colors.textSecondary)
                    Pill("${result.seeds}", health, icon = Icons.Rounded.ArrowUpward)
                    Pill("${result.leeches}", colors.textTertiary, icon = Icons.Rounded.ArrowDownward)
                    if (result.quality.isNotBlank()) Pill(result.quality, colors.accent)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    buildString {
                        append(result.foundOn.take(3).joinToString(" · ").ifBlank { result.source.displayName })
                        if (result.foundOn.size > 3) append(" +${result.foundOn.size - 3}")
                        if (result.uploadDate.isNotBlank()) append("  ·  ${result.uploadDate.take(10)}")
                    },
                    style = MaterialTheme.typography.labelSmall, color = colors.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.width(10.dp))
            SoftIconButton(Icons.Rounded.Download, "Download", onQuickDownload, size = 42.dp, loading = resolving)
        }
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
    val health = healthColor(result)
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp).animateContentSize()) {
        Row(verticalAlignment = Alignment.Top) {
            if (result.thumbnailUrl != null) {
                AsyncImage(
                    result.thumbnailUrl, null,
                    Modifier.size(width = 84.dp, height = 122.dp).clip(RoundedCornerShape(14.dp)), contentScale = ContentScale.Crop,
                )
            } else {
                IconTile(result.category.icon, result.category.tint, size = 60.dp, corner = 18.dp)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(result.name, style = MaterialTheme.typography.titleMedium, color = colors.onSurface, maxLines = 4, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill(result.category.displayName, result.category.tint, icon = result.category.icon)
                    if (result.quality.isNotBlank()) Pill(result.quality, colors.accent)
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        DDCard(Modifier.fillMaxWidth(), shape = DDShapes.group, color = colors.surface) {
            Row(Modifier.padding(vertical = 14.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                Metric("Size", result.sizeFormatted.ifBlank { "?" }, colors.onSurface, Modifier.weight(1f))
                Metric("Seeders", "${result.seeds}", health, Modifier.weight(1f))
                Metric("Leechers", "${result.leeches}", colors.onSurface, Modifier.weight(1f))
                Metric("Indexes", "${result.foundOn.size.coerceAtLeast(1)}", colors.onSurface, Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("FOUND ON", style = MaterialTheme.typography.labelMedium, color = colors.textTertiary)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            result.foundOn.ifEmpty { listOf(result.source.displayName) }.forEach { Pill(it, colors.textSecondary) }
            if (result.origin.isNotBlank()) Pill("via ${result.origin}", colors.textTertiary)
        }
        if (result.uploadDate.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text("Uploaded ${result.uploadDate}", style = MaterialTheme.typography.bodySmall, color = colors.textTertiary)
        }

        Spacer(Modifier.height(22.dp))
        PrimaryButton("Download", { onDownload(false) }, Modifier.fillMaxWidth(), enabled = !resolving, loading = resolving, icon = Icons.Rounded.Download)
        Spacer(Modifier.height(10.dp))
        SecondaryButton("Download in order · watch while it loads", { onDownload(true) }, Modifier.fillMaxWidth(), icon = Icons.Rounded.PlayCircle, enabled = !resolving)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Copy magnet", onCopy, Modifier.weight(1f), icon = Icons.Rounded.ContentCopy, tint = colors.textSecondary)
            SecondaryButton("Share", onShare, Modifier.weight(1f), icon = Icons.Rounded.Share, tint = colors.textSecondary)
        }
    }
}

@Composable
private fun Metric(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    val colors = DDThemeColors.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = valueColor, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
    }
}
