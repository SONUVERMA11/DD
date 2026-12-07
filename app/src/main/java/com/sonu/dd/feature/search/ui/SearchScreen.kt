package com.sonu.dd.feature.search.ui

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonu.dd.core.domain.model.TorrentSource
import com.sonu.dd.core.ui.components.DDCard
import com.sonu.dd.core.ui.components.DDChip
import com.sonu.dd.core.ui.components.GroupDivider
import com.sonu.dd.core.ui.components.IconTile
import com.sonu.dd.core.ui.components.PrimaryButton
import com.sonu.dd.core.ui.components.SectionLabel
import com.sonu.dd.core.ui.components.SoftIconButton
import com.sonu.dd.core.ui.components.pressable
import com.sonu.dd.core.ui.theme.DDShapes
import com.sonu.dd.core.ui.theme.DDThemeColors
import com.sonu.dd.core.ui.theme.TileColors
import kotlinx.coroutines.delay

private data class Browse(val label: String, val query: String, val icon: ImageVector, val tint: Color)

private val BROWSE = listOf(
    Browse("Movies", "1080p", Icons.Rounded.Movie, TileColors.Pink),
    Browse("TV shows", "S01 1080p", Icons.Rounded.Tv, TileColors.Indigo),
    Browse("Music", "FLAC", Icons.Rounded.MusicNote, TileColors.Purple),
    Browse("Books", "epub", Icons.Rounded.MenuBook, TileColors.Orange),
    Browse("Games", "repack", Icons.Rounded.SportsEsports, TileColors.Green),
    Browse("Apps", "x64", Icons.Rounded.Computer, TileColors.Blue),
)

private val TRENDING = listOf("2160p HDR", "1080p WEB-DL", "FLAC 24bit", "epub", "ubuntu", "Blender open movie", "audiobook", "4K remux")

/**
 * Home: hero search, browse tiles, recent searches and trending terms.
 */
@Composable
fun SearchScreen(
    viewModel: SearchViewModel = hiltViewModel(),
    onSearch: (String) -> Unit,
    onAddLink: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val colors = DDThemeColors.current
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val indexCount = TorrentSource.entries.size - 1

    // A magnet on the clipboard becomes a one-tap card.
    var clipMagnet by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        delay(400) // clipboard is readable only once the window has focus
        val clip = (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
            ?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()?.trim()
        if (clip != null && clip.startsWith("magnet:", true)) clipMagnet = clip
    }

    val placeholders = listOf("Search movies, music, books…", "Try \"ubuntu\"", "Try \"FLAC\"", "Search 12 indexes at once")
    var placeholderIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) { delay(2800); placeholderIndex = (placeholderIndex + 1) % placeholders.size }
    }

    fun submit(q: String) {
        val t = q.trim()
        if (t.isBlank()) return
        focus.clearFocus()
        viewModel.updateQuery(t)
        onSearch(t)
    }

    LazyColumn(
        modifier.fillMaxSize().background(colors.background),
        contentPadding = PaddingValues(bottom = 130.dp),
    ) {
        // ── Brand header ───────────────────────────────────
        item {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(40.dp).clip(DDShapes.chip)
                        .background(Brush.linearGradient(colors.accentGradient, Offset.Zero, Offset(120f, 140f))),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("DD", color = Color.White, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp))
                        Icon(Icons.Rounded.ArrowDownward, null, tint = Color.White, modifier = Modifier.size(10.dp).padding(bottom = 2.dp))
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Deep Downloader", style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
                    Text("$indexCount indexes · results stream in live", style = MaterialTheme.typography.bodySmall, color = colors.textTertiary)
                }
            }
        }

        // ── Title + hero search ────────────────────────────
        item {
            Text(
                "Find anything.",
                style = MaterialTheme.typography.displayMedium, color = colors.onBackground,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 14.dp),
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    .shadow(if (colors.isDark) 18.dp else 10.dp, DDShapes.card, ambientColor = colors.accent.copy(alpha = 0.18f), spotColor = colors.accent.copy(alpha = 0.22f))
                    .clip(DDShapes.card).background(colors.surface).border(1.dp, colors.cardBorder, DDShapes.card)
                    .padding(start = 16.dp, end = 8.dp).height(58.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, null, tint = colors.accent, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (uiState.query.isEmpty()) {
                        AnimatedContent(
                            placeholderIndex,
                            transitionSpec = { (fadeIn() + slideInVertically { it / 2 }) togetherWith (fadeOut() + slideOutVertically { -it / 2 }) },
                            label = "ph",
                        ) { i ->
                            Text(placeholders[i], style = MaterialTheme.typography.bodyLarge, color = colors.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    BasicTextField(
                        value = uiState.query,
                        onValueChange = viewModel::updateQuery,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                        cursorBrush = SolidColor(colors.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submit(uiState.query) }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (uiState.query.isNotEmpty()) {
                    SoftIconButton(Icons.Rounded.Close, "Clear", { viewModel.updateQuery("") }, tint = colors.textSecondary, size = 32.dp)
                    Spacer(Modifier.width(6.dp))
                    SoftIconButton(Icons.Rounded.Search, "Search", { submit(uiState.query) }, size = 40.dp)
                }
            }
        }

        // ── Clipboard magnet ───────────────────────────────
        item {
            AnimatedVisibility(clipMagnet != null) {
                val magnet = clipMagnet ?: return@AnimatedVisibility
                DDCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconTile(Icons.Rounded.Link, TileColors.Teal, size = 40.dp, corner = 12.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Magnet link on your clipboard", style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                            Text(
                                Regex("[?&]dn=([^&]+)").find(magnet)?.groupValues?.get(1)
                                    ?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrNull() } ?: magnet.take(60),
                                style = MaterialTheme.typography.bodySmall, color = colors.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        PrimaryButton("Download", { onAddLink(magnet); clipMagnet = null }, Modifier.height(40.dp))
                    }
                }
            }
        }

        // ── Browse tiles ───────────────────────────────────
        item {
            SectionLabel("Browse")
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BROWSE.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { b ->
                            DDCard(Modifier.weight(1f), onClick = { submit(b.query) }) {
                                Column(Modifier.padding(14.dp)) {
                                    IconTile(b.icon, b.tint, size = 38.dp, corner = 11.dp)
                                    Spacer(Modifier.height(12.dp))
                                    Text(b.label, style = MaterialTheme.typography.titleSmall, color = colors.onSurface, maxLines = 1)
                                    Text(b.query, style = MaterialTheme.typography.labelSmall, color = colors.textTertiary, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        // ── Recent ─────────────────────────────────────────
        if (recentSearches.isNotEmpty()) {
            item {
                SectionLabel("Recent") {
                    Text(
                        "Clear", style = MaterialTheme.typography.labelMedium, color = colors.accent,
                        modifier = Modifier.pressable { viewModel.clearAllHistory() },
                    )
                }
                DDCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp), shape = DDShapes.group) {
                    val list = recentSearches.take(6)
                    list.forEachIndexed { i, search ->
                        Row(
                            Modifier.fillMaxWidth().pressable { submit(search.query) }.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.History, null, tint = colors.textTertiary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(14.dp))
                            Text(
                                search.query, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface,
                                modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            SoftIconButton(Icons.Rounded.Close, "Remove", { viewModel.deleteSearchHistory(search.query) }, tint = colors.textTertiary, size = 32.dp)
                        }
                        if (i < list.lastIndex) GroupDivider(indent = 48.dp)
                    }
                }
            }
        }

        // ── Trending ───────────────────────────────────────
        item {
            SectionLabel("Popular right now")
            TrendingChips(onPick = { submit(it) })
        }

        item {
            Text(
                "DD searches public indexes and never hosts files. Download only what you have the right to.",
                style = MaterialTheme.typography.bodySmall, color = colors.textTertiary,
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 28.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrendingChips(onPick: (String) -> Unit) {
    FlowRow(
        Modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TRENDING.forEachIndexed { i, term ->
            DDChip(term, selected = false, onClick = { onPick(term) }, icon = if (i < 2) Icons.Rounded.LocalFireDepartment else null)
        }
    }
}
