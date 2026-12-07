package com.sonu.dd.feature.settings.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonu.dd.BuildConfig
import com.sonu.dd.core.domain.model.TorrentSource
import com.sonu.dd.core.ui.components.GradientCard
import com.sonu.dd.core.ui.components.InsetGroup
import com.sonu.dd.core.ui.components.InsetRow
import com.sonu.dd.core.ui.components.LargeTitle
import com.sonu.dd.core.ui.components.Pill
import com.sonu.dd.core.ui.components.SegmentedControl
import com.sonu.dd.core.ui.components.ToggleRow
import com.sonu.dd.core.ui.components.pressable
import com.sonu.dd.core.ui.theme.DDShapes
import com.sonu.dd.core.ui.theme.DDTheme
import com.sonu.dd.core.ui.theme.DDThemeColors
import com.sonu.dd.core.ui.theme.TileColors
import com.sonu.dd.core.ui.theme.toColorScheme
import com.sonu.dd.feature.search.data.TorznabEndpoint

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = DDThemeColors.current
    var showTorznab by remember { mutableStateOf(false) }
    var showProxy by remember { mutableStateOf(false) }
    var speedDialog by remember { mutableStateOf<String?>(null) } // "down" / "up"
    var historyCleared by remember { mutableStateOf(false) }

    val sources = TorrentSource.entries.filter { it != TorrentSource.TORZNAB }
    val enabledCount = sources.count { state.isSourceEnabled(it) }

    LazyColumn(
        modifier.fillMaxSize().background(colors.background),
        contentPadding = PaddingValues(bottom = 130.dp),
    ) {
        item { LargeTitle("Settings", subtitle = "Version ${BuildConfig.VERSION_NAME}") }

        // ━━━ Appearance ━━━
        item {
            InsetGroup(header = "Appearance") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(DDTheme.entries.toList()) { theme ->
                        ThemeCard(theme, state.theme == theme) { viewModel.setTheme(theme) }
                    }
                }
                ToggleRow("Follow system", "Switch dark and light with the phone", state.followSystem, viewModel::setFollowSystem, Icons.Rounded.BrightnessAuto, TileColors.Indigo)
                SegmentRow("Animations", Icons.Rounded.Animation, TileColors.Purple, listOf("Full", "Reduced", "Off"), state.animationLevel, viewModel::setAnimationLevel)
            }
        }

        // ━━━ Search indexes ━━━
        item {
            InsetGroup(
                header = "Search indexes",
                footer = "Every enabled index is searched at the same time; results appear as each one answers. $enabledCount of ${sources.size} on.",
            ) {
                sources.forEach { source ->
                    val (icon, tint) = sourceVisual(source)
                    ToggleRow(source.displayName, source.description, state.isSourceEnabled(source), { viewModel.setSourceEnabled(source, it) }, icon, tint)
                }
                InsetRow(
                    "Jackett / Prowlarr",
                    if (state.torznab.isEmpty()) "Add your own Torznab server for 500+ more indexes"
                    else "${state.torznab.size} endpoint${if (state.torznab.size > 1) "s" else ""} · ${state.torznab.joinToString { it.name }}",
                    Icons.Rounded.Hub, TileColors.Mint, onClick = { showTorznab = true },
                )
                SliderRow("Wait for slow indexes", "${state.searchTimeoutSec} s", Icons.Rounded.Search, TileColors.Gray, state.searchTimeoutSec, 5, 30, divider = false) { viewModel.setSearchTimeout(it) }
            }
        }

        // ━━━ Speed ━━━
        item {
            InsetGroup(header = "Speed", footer = "Letting Android run DD in the background is the single biggest speed win on most phones.") {
                InsetRow(
                    "Download limit", if (state.downloadLimitKb == 0) "Unlimited" else "${state.downloadLimitKb} KB/s",
                    Icons.Rounded.ArrowDownward, TileColors.Blue, onClick = { speedDialog = "down" },
                )
                InsetRow(
                    "Upload limit", if (state.uploadLimitKb == 0) "Unlimited · sharing back gets you faster peers" else "${state.uploadLimitKb} KB/s",
                    Icons.Rounded.ArrowUpward, TileColors.Green, onClick = { speedDialog = "up" },
                )
                SliderRow("Max connections", "${state.maxConnections}", Icons.Rounded.Hub, TileColors.Cyan, state.maxConnections, 100, 1000, step = 50) { viewModel.setMaxConnections(it) }
                SliderRow("Downloads at once", "${state.simultaneousDownloads}", Icons.Rounded.Storage, TileColors.Teal, state.simultaneousDownloads, 1, 8) { viewModel.setSimultaneousDownloads(it) }
                ToggleRow("Extra public trackers", "Adds ~100 fresh trackers to every torrent", state.extraTrackers, viewModel::setExtraTrackers, Icons.Rounded.Language, TileColors.Orange)
                ToggleRow("DHT", "Find peers without trackers", state.dhtEnabled, viewModel::setDhtEnabled, Icons.Rounded.Dns, TileColors.Yellow)
                BatteryOptimizationRow()
            }
        }

        // ━━━ Downloads ━━━
        item {
            InsetGroup(header = "Downloads", footer = "Files are saved to Download/DD on your phone.") {
                ToggleRow("Download in order by default", "Play videos while they download", state.sequentialDefault, viewModel::setSequentialDefault, Icons.Rounded.PlayCircle, TileColors.Pink)
                ToggleRow("Wi-Fi only", "Pause on mobile data", state.wifiOnly, viewModel::setWifiOnly, Icons.Rounded.Wifi, TileColors.Blue)
                ToggleRow("Resume on start", "Continue unfinished downloads after a restart", state.autoResume, viewModel::setAutoResume, Icons.Rounded.Restore, TileColors.Indigo)
                ToggleRow("Keep seeding when done", "Share finished files back", state.seedAfterDone, viewModel::setSeedAfterDone, Icons.Rounded.Share, TileColors.Green)
                ToggleRow("Show in Gallery and Music", "Let other apps see finished media", state.autoSaveGallery, viewModel::setAutoSaveGallery, Icons.Rounded.PhotoLibrary, TileColors.Purple)
                ToggleRow("Alert on problems", "Notify when a download hits an error", state.failedAlert, viewModel::setFailedAlert, Icons.Rounded.NotificationsActive, TileColors.Red, divider = false)
            }
        }

        // ━━━ Network & privacy ━━━
        item {
            InsetGroup(header = "Network & privacy") {
                ToggleRow("Secure DNS", "Encrypted DNS gets around sites blocked by your provider", state.secureDns, viewModel::setSecureDns, Icons.Rounded.Shield, TileColors.Green)
                InsetRow(
                    "Proxy",
                    if (state.proxyEnabled) "${if (state.proxyType == 1) "SOCKS5" else "HTTP"} ${state.proxyHost}:${state.proxyPort}" else "Off",
                    Icons.Rounded.VpnLock, TileColors.Gray, onClick = { showProxy = true },
                )
                ToggleRow("Anonymous mode", "Hide client details from peers and trackers", state.anonymousMode, viewModel::setAnonymousMode, Icons.Rounded.VisibilityOff, TileColors.Indigo)
                ToggleRow("Incognito", "Don't keep search history", state.incognito, viewModel::setIncognito, Icons.Rounded.VisibilityOff, TileColors.Brown)
                InsetRow(
                    if (historyCleared) "Search history cleared" else "Clear search history and cache", null,
                    Icons.Rounded.DeleteSweep, TileColors.Red, divider = false, titleColor = colors.error,
                    onClick = { viewModel.clearSearchHistory(); historyCleared = true },
                    trailing = { },
                )
            }
        }

        // ━━━ About ━━━
        item {
            GradientCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 22.dp)) {
                Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(64.dp).clip(RoundedCornerShape(18.dp))
                            .background(Brush.linearGradient(colors.accentGradient)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("DD", color = Color.White, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.5).sp))
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Deep Downloader", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
                    Text("Version ${BuildConfig.VERSION_NAME} · made by Sonu Verma", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Pill("Free", colors.success)
                        Pill("Open source", colors.accent)
                        Pill("No ads", colors.accentSecondary)
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "DD searches public indexes and never hosts files. You are responsible for what you download; respect copyright law where you live.",
                        style = MaterialTheme.typography.bodySmall, color = colors.textTertiary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
        }
    }

    if (showTorznab) TorznabDialog(state.torznab, viewModel::addTorznab, viewModel::removeTorznab) { showTorznab = false }
    if (showProxy) ProxyDialog(state, { enabled, host, port, type -> viewModel.setProxy(enabled, host, port, type); showProxy = false }) { showProxy = false }
    speedDialog?.let { which ->
        SpeedLimitDialog(
            title = if (which == "down") "Download limit" else "Upload limit",
            current = if (which == "down") state.downloadLimitKb else state.uploadLimitKb,
            onSave = { if (which == "down") viewModel.setDownloadLimitKb(it) else viewModel.setUploadLimitKb(it); speedDialog = null },
            onDismiss = { speedDialog = null },
        )
    }
}

private fun sourceVisual(source: TorrentSource): Pair<ImageVector, Color> = when (source) {
    TorrentSource.KNABEN -> Icons.Rounded.Hub to TileColors.Indigo
    TorrentSource.TPB -> Icons.Rounded.Language to TileColors.Blue
    TorrentSource.YTS -> Icons.Rounded.Movie to TileColors.Pink
    TorrentSource.TORRENTS_CSV -> Icons.Rounded.Storage to TileColors.Gray
    TorrentSource.BITSEARCH -> Icons.Rounded.Search to TileColors.Teal
    TorrentSource.THE_RARBG -> Icons.Rounded.Theaters to TileColors.Purple
    TorrentSource.LIME_TORRENTS -> Icons.Rounded.Language to TileColors.Green
    TorrentSource.NYAA -> Icons.Rounded.Tv to TileColors.Red
    TorrentSource.EZTV -> Icons.Rounded.Tv to TileColors.Cyan
    TorrentSource.X1337 -> Icons.Rounded.Language to TileColors.Yellow
    TorrentSource.INTERNET_ARCHIVE -> Icons.Rounded.AccountBalance to TileColors.Brown
    TorrentSource.TORZNAB -> Icons.Rounded.Hub to TileColors.Mint
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// Rows
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Composable
private fun SliderRow(
    title: String, valueLabel: String, icon: ImageVector, tint: Color,
    value: Int, min: Int, max: Int, step: Int = 1, divider: Boolean = true,
    onValueChange: (Int) -> Unit,
) {
    val colors = DDThemeColors.current
    var local by remember(value) { mutableFloatStateOf(value.toFloat()) }
    InsetRow(
        title = title, icon = icon, iconTint = tint, divider = false,
        trailing = { Text(valueLabel, style = MaterialTheme.typography.labelLarge, color = colors.accent) },
    )
    Slider(
        value = local,
        onValueChange = { local = it },
        onValueChangeFinished = { onValueChange(local.toInt()) },
        valueRange = min.toFloat()..max.toFloat(),
        steps = ((max - min) / step - 1).coerceAtLeast(0),
        colors = SliderDefaults.colors(
            thumbColor = Color.White, activeTrackColor = colors.accent, inactiveTrackColor = colors.surfaceVariant,
            activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent,
        ),
        modifier = Modifier.padding(start = 62.dp, end = 16.dp).padding(bottom = 4.dp),
    )
    if (divider) HorizontalDivider(Modifier.padding(start = 62.dp), thickness = 0.8.dp, color = colors.separator)
}

@Composable
private fun SegmentRow(title: String, icon: ImageVector, tint: Color, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    InsetRow(title = title, icon = icon, iconTint = tint, divider = false)
    SegmentedControl(options, selected, onSelect, Modifier.padding(start = 62.dp, end = 16.dp, bottom = 14.dp))
}

/** Android kills background downloads aggressively unless the app is exempt from battery optimization. */
@SuppressLint("BatteryLife")
@Composable
private fun BatteryOptimizationRow() {
    val context = LocalContext.current
    val colors = DDThemeColors.current
    val pm = context.getSystemService(PowerManager::class.java)
    var exempt by remember { mutableStateOf(pm?.isIgnoringBatteryOptimizations(context.packageName) == true) }
    InsetRow(
        "Run in background without limits",
        if (exempt) "Allowed. Battery saver won't stop downloads." else "Tap to allow, so downloads keep going with the screen off",
        Icons.Rounded.BatteryChargingFull, if (exempt) TileColors.Green else TileColors.Orange, divider = false,
        onClick = {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }.onFailure {
                runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            exempt = pm?.isIgnoringBatteryOptimizations(context.packageName) == true
        },
        trailing = if (exempt) ({ Icon(Icons.Rounded.CheckCircle, null, tint = colors.success, modifier = Modifier.size(22.dp)) }) else null,
    )
}

@Composable
private fun ThemeCard(theme: DDTheme, selected: Boolean, onClick: () -> Unit) {
    val scheme = remember(theme) { theme.toColorScheme() }
    val colors = DDThemeColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.pressable(onClick = onClick)) {
        Box(
            Modifier.width(88.dp).height(112.dp).clip(RoundedCornerShape(16.dp))
                .background(scheme.background)
                .border(if (selected) 2.dp else 1.dp, if (selected) colors.accent else colors.cardBorder, RoundedCornerShape(16.dp))
                .padding(10.dp),
        ) {
            Column {
                Box(Modifier.width(40.dp).height(8.dp).clip(RoundedCornerShape(4.dp)).background(scheme.onBackground.copy(alpha = 0.85f)))
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(9.dp)).background(scheme.surface).border(1.dp, scheme.cardBorder, RoundedCornerShape(9.dp)).padding(7.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(14.dp).clip(RoundedCornerShape(4.dp)).background(scheme.accent))
                        Spacer(Modifier.width(6.dp))
                        Column {
                            Box(Modifier.width(30.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(scheme.onSurface.copy(alpha = 0.7f)))
                            Spacer(Modifier.height(3.dp))
                            Box(Modifier.width(20.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(scheme.textTertiary))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth(0.75f).height(16.dp).clip(RoundedCornerShape(8.dp)).background(Brush.horizontalGradient(scheme.accentGradient)))
            }
            if (selected) {
                Icon(Icons.Rounded.CheckCircle, null, tint = colors.accent, modifier = Modifier.size(18.dp).align(Alignment.BottomEnd))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(theme.displayName, style = MaterialTheme.typography.labelMedium, color = if (selected) colors.accent else colors.textSecondary)
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// Dialogs
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Composable
private fun fieldColors(): TextFieldColors {
    val c = DDThemeColors.current
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = c.accent, unfocusedBorderColor = c.cardBorder,
        focusedTextColor = c.onSurface, unfocusedTextColor = c.onSurface,
        focusedLabelColor = c.accent, unfocusedLabelColor = c.textTertiary, cursorColor = c.accent,
    )
}

@Composable
private fun DDDialog(
    title: String, onDismiss: () -> Unit,
    confirm: @Composable () -> Unit, dismiss: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = DDThemeColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceElevated, shape = DDShapes.card,
        titleContentColor = colors.onSurface, textContentColor = colors.textSecondary,
        title = { Text(title) }, text = content, confirmButton = confirm, dismissButton = dismiss,
    )
}

@Composable
private fun TorznabDialog(
    endpoints: List<TorznabEndpoint>,
    onAdd: (TorznabEndpoint) -> Unit,
    onRemove: (TorznabEndpoint) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = DDThemeColors.current
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var key by remember { mutableStateOf("") }
    val urlValid = url.trim().startsWith("http", true)

    DDDialog(
        "Jackett / Prowlarr", onDismiss,
        confirm = {
            TextButton(enabled = urlValid, onClick = {
                onAdd(TorznabEndpoint(name.trim().ifBlank { "Torznab" }, url.trim(), key.trim()))
                name = ""; url = ""; key = ""
            }) { Text("Add", color = if (urlValid) colors.accent else colors.textTertiary, fontWeight = FontWeight.Bold) }
        },
        dismiss = { TextButton(onClick = onDismiss) { Text("Done", color = colors.accent) } },
    ) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                "Run Jackett or Prowlarr (free, on a PC or a free cloud VM) and paste its Torznab feed URL, e.g. http://192.168.1.10:9117/api/v2.0/indexers/all/results/torznab",
                style = MaterialTheme.typography.bodySmall, color = colors.textTertiary,
            )
            Spacer(Modifier.height(10.dp))
            endpoints.forEach { ep ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(ep.name, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                        Text(ep.url, style = MaterialTheme.typography.labelSmall, color = colors.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { onRemove(ep) }) { Icon(Icons.Rounded.Delete, "Remove", tint = colors.error) }
                }
            }
            if (endpoints.isNotEmpty()) HorizontalDivider(Modifier.padding(vertical = 8.dp), color = colors.separator)
            OutlinedTextField(name, { name = it }, label = { Text("Name (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = fieldColors(), shape = DDShapes.chip)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                url, { url = it }, label = { Text("Torznab URL") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), colors = fieldColors(), shape = DDShapes.chip,
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(key, { key = it }, label = { Text("API key") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = fieldColors(), shape = DDShapes.chip)
        }
    }
}

@Composable
private fun ProxyDialog(
    state: SettingsUiState,
    onSave: (Boolean, String, Int, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = DDThemeColors.current
    var enabled by remember { mutableStateOf(state.proxyEnabled) }
    var host by remember { mutableStateOf(state.proxyHost) }
    var port by remember { mutableStateOf(state.proxyPort.toString()) }
    var type by remember { mutableIntStateOf(state.proxyType) }

    DDDialog(
        "Proxy", onDismiss,
        confirm = { TextButton(onClick = { onSave(enabled, host, port.toIntOrNull()?.coerceIn(1, 65535) ?: 1080, type) }) { Text("Save", color = colors.accent, fontWeight = FontWeight.Bold) } },
        dismiss = { TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textSecondary) } },
    ) {
        Column {
            Text("Used for both search and downloads. Handy when indexes are blocked on your network.", style = MaterialTheme.typography.bodySmall, color = colors.textTertiary)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Use proxy", Modifier.weight(1f), color = colors.onSurface)
                Switch(checked = enabled, onCheckedChange = { enabled = it })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = type == 1, onClick = { type = 1 }, label = { Text("SOCKS5") })
                FilterChip(selected = type == 0, onClick = { type = 0 }, label = { Text("HTTP") })
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(host, { host = it }, label = { Text("Host") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = fieldColors(), shape = DDShapes.chip)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                port, { port = it.filter(Char::isDigit).take(5) }, label = { Text("Port") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), colors = fieldColors(), shape = DDShapes.chip,
            )
        }
    }
}

@Composable
private fun SpeedLimitDialog(title: String, current: Int, onSave: (Int) -> Unit, onDismiss: () -> Unit) {
    val colors = DDThemeColors.current
    var text by remember { mutableStateOf(if (current == 0) "" else current.toString()) }
    DDDialog(
        title, onDismiss,
        confirm = { TextButton(onClick = { onSave(text.toIntOrNull() ?: 0) }) { Text("Save", color = colors.accent, fontWeight = FontWeight.Bold) } },
        dismiss = { TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textSecondary) } },
    ) {
        Column {
            OutlinedTextField(
                text, { text = it.filter(Char::isDigit).take(7) }, label = { Text("KB/s · empty means unlimited") },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(), colors = fieldColors(), shape = DDShapes.chip,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Unlimited", 512 to "512 KB", 2048 to "2 MB", 10240 to "10 MB").forEach { (v, label) ->
                    val on = (text.toIntOrNull() ?: 0) == v
                    FilterChip(selected = on, onClick = { text = if (v == 0) "" else v.toString() }, label = { Text(label) })
                }
            }
        }
    }
}
