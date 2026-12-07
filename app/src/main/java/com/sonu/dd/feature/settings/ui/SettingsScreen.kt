package com.sonu.dd.feature.settings.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonu.dd.BuildConfig
import com.sonu.dd.core.domain.model.TorrentSource
import com.sonu.dd.core.ui.theme.*
import com.sonu.dd.feature.search.data.TorznabEndpoint

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = DDThemeColors.current
    val context = LocalContext.current
    var showTorznab by remember { mutableStateOf(false) }
    var showProxy by remember { mutableStateOf(false) }
    var speedDialog by remember { mutableStateOf<String?>(null) } // "down" / "up"
    var historyCleared by remember { mutableStateOf(false) }

    LazyColumn(
        modifier.fillMaxSize().background(colors.materialScheme.background),
        contentPadding = PaddingValues(bottom = 120.dp),
    ) {
        item {
            Text(
                "Settings", style = MaterialTheme.typography.displaySmall, color = colors.materialScheme.onBackground,
                fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 24.dp, top = 48.dp, bottom = 16.dp),
            )
        }

        // ━━━ SEARCH SOURCES ━━━
        item { SectionHeader("Search indexes", Icons.Default.TravelExplore) }
        item {
            Text(
                "Every enabled index is searched at the same time. Results appear as each one answers.",
                style = MaterialTheme.typography.bodySmall, color = colors.textTertiary,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
        items(TorrentSource.entries.filter { it != TorrentSource.TORZNAB }) { source ->
            SettingsToggle(source.displayName, source.description, state.isSourceEnabled(source)) {
                viewModel.setSourceEnabled(source, it)
            }
        }
        item {
            SettingsRow(
                title = "Jackett / Prowlarr (Torznab)",
                subtitle = if (state.torznab.isEmpty()) "Add your own server to search 500+ more indexes"
                else "${state.torznab.size} endpoint(s): ${state.torznab.joinToString { it.name }}",
                icon = Icons.Default.Hub,
            ) { showTorznab = true }
        }
        item {
            SettingsSlider("Wait for slow indexes (seconds)", state.searchTimeoutSec, 5, 30) { viewModel.setSearchTimeout(it) }
        }

        // ━━━ SPEED ━━━
        item { SectionHeader("Speed", Icons.Default.Speed) }
        item {
            SettingsRow(
                "Download limit",
                if (state.downloadLimitKb == 0) "Unlimited (fastest)" else "${state.downloadLimitKb} KB/s",
                Icons.Default.ArrowDownward,
            ) { speedDialog = "down" }
        }
        item {
            SettingsRow(
                "Upload limit",
                if (state.uploadLimitKb == 0) "Unlimited — sharing back gets you faster peers" else "${state.uploadLimitKb} KB/s",
                Icons.Default.ArrowUpward,
            ) { speedDialog = "up" }
        }
        item {
            SettingsSlider("Max connections", state.maxConnections, 100, 1000, step = 50) { viewModel.setMaxConnections(it) }
        }
        item { SettingsSlider("Downloads at the same time", state.simultaneousDownloads, 1, 8) { viewModel.setSimultaneousDownloads(it) } }
        item {
            SettingsToggle("Extra public trackers", "Adds ~100 fresh public trackers to every torrent for more peers", state.extraTrackers) {
                viewModel.setExtraTrackers(it)
            }
        }
        item { SettingsToggle("DHT", "Find peers without trackers (recommended)", state.dhtEnabled) { viewModel.setDhtEnabled(it) } }
        item { BatteryOptimizationRow() }

        // ━━━ DOWNLOADS ━━━
        item { SectionHeader("Downloads", Icons.Default.Download) }
        item {
            SettingsToggle("Download in order by default", "Play videos while they download (a little slower)", state.sequentialDefault) {
                viewModel.setSequentialDefault(it)
            }
        }
        item { SettingsToggle("Wi-Fi only", "Pause downloads on mobile data", state.wifiOnly) { viewModel.setWifiOnly(it) } }
        item { SettingsToggle("Resume on start", "Continue unfinished downloads when the app or phone restarts", state.autoResume) { viewModel.setAutoResume(it) } }
        item { SettingsToggle("Keep seeding when done", "Share finished files back (uses upload & battery)", state.seedAfterDone) { viewModel.setSeedAfterDone(it) } }
        item { SettingsToggle("Show in Gallery / Music", "Let other apps see finished media files", state.autoSaveGallery) { viewModel.setAutoSaveGallery(it) } }
        item { SettingsToggle("Alert on problems", "Notify when a download hits an error", state.failedAlert) { viewModel.setFailedAlert(it) } }
        item {
            Text(
                "Files are saved to Download/DD",
                style = MaterialTheme.typography.bodySmall, color = colors.textTertiary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
        }

        // ━━━ NETWORK & PRIVACY ━━━
        item { SectionHeader("Network & privacy", Icons.Default.Security) }
        item {
            SettingsToggle("Secure DNS", "Encrypted DNS (Cloudflare / Google) — gets around sites blocked by your ISP's DNS", state.secureDns) {
                viewModel.setSecureDns(it)
            }
        }
        item {
            SettingsRow(
                "Proxy",
                if (state.proxyEnabled) "${if (state.proxyType == 1) "SOCKS5" else "HTTP"} ${state.proxyHost}:${state.proxyPort} — used for search and downloads"
                else "Off. Use one if indexes are blocked on your network",
                Icons.Default.VpnLock,
            ) { showProxy = true }
        }
        item { SettingsToggle("Anonymous mode", "Hide client details from peers and trackers", state.anonymousMode) { viewModel.setAnonymousMode(it) } }
        item { SettingsToggle("Incognito", "Don't save search history", state.incognito) { viewModel.setIncognito(it) } }
        item {
            SettingsButton(if (historyCleared) "Search history cleared" else "Clear search history & cache", Icons.Default.DeleteSweep) {
                viewModel.clearSearchHistory(); historyCleared = true
            }
        }

        // ━━━ APPEARANCE ━━━
        item { SectionHeader("Appearance", Icons.Default.Palette) }
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(DDTheme.entries.toList()) { theme ->
                    ThemePreviewCard(theme = theme, isSelected = state.theme == theme, onClick = { viewModel.setTheme(theme) })
                }
            }
        }
        item { SettingsToggle("Follow system theme", "Switch dark / light with the phone", state.followSystem) { viewModel.setFollowSystem(it) } }
        item { SettingsSegment("Animations", listOf("Full", "Reduced", "Off"), state.animationLevel) { viewModel.setAnimationLevel(it) } }

        // ━━━ ABOUT ━━━
        item { SectionHeader("About", Icons.Default.Info) }
        item {
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp).clip(RoundedCornerShape(16.dp))
                    .background(colors.materialScheme.surface).padding(24.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text("DD", style = MaterialTheme.typography.displayMedium, color = colors.accent, fontWeight = FontWeight.ExtraBold)
                    Text("Deep Downloader", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    Text("Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelMedium, color = colors.textTertiary)
                    Spacer(Modifier.height(12.dp))
                    Text("Made with ❤️ by Sonu Verma", style = MaterialTheme.typography.bodyMedium, color = colors.accent, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "DD searches public indexes and does not host any files.\nYou are responsible for what you download — respect copyright law where you live.",
                        style = MaterialTheme.typography.bodySmall, color = colors.textTertiary,
                    )
                }
            }
        }
    }

    if (showTorznab) TorznabDialog(
        endpoints = state.torznab,
        onAdd = viewModel::addTorznab,
        onRemove = viewModel::removeTorznab,
        onDismiss = { showTorznab = false },
    )

    if (showProxy) ProxyDialog(
        state = state,
        onSave = { enabled, host, port, type -> viewModel.setProxy(enabled, host, port, type); showProxy = false },
        onDismiss = { showProxy = false },
    )

    speedDialog?.let { which ->
        SpeedLimitDialog(
            title = if (which == "down") "Download limit" else "Upload limit",
            current = if (which == "down") state.downloadLimitKb else state.uploadLimitKb,
            onSave = {
                if (which == "down") viewModel.setDownloadLimitKb(it) else viewModel.setUploadLimitKb(it)
                speedDialog = null
            },
            onDismiss = { speedDialog = null },
        )
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// Dialogs
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Torznab endpoints") },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    "Run Jackett or Prowlarr (free, on a PC or a free cloud VM) and paste the Torznab feed URL here. " +
                        "Example: http://192.168.1.10:9117/api/v2.0/indexers/all/results/torznab",
                    style = MaterialTheme.typography.bodySmall, color = colors.textTertiary,
                )
                Spacer(Modifier.height(8.dp))
                endpoints.forEach { ep ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(ep.name, style = MaterialTheme.typography.titleSmall)
                            Text(ep.url, style = MaterialTheme.typography.labelSmall, color = colors.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { onRemove(ep) }) { Icon(Icons.Default.Delete, "Remove", tint = colors.materialScheme.error) }
                    }
                }
                if (endpoints.isNotEmpty()) HorizontalDivider(Modifier.padding(vertical = 8.dp))
                OutlinedTextField(name, { name = it }, label = { Text("Name (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    url, { url = it }, label = { Text("Torznab URL") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                OutlinedTextField(key, { key = it }, label = { Text("API key") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(enabled = urlValid, onClick = {
                onAdd(TorznabEndpoint(name.trim().ifBlank { "Torznab" }, url.trim(), key.trim()))
                name = ""; url = ""; key = ""
            }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
private fun ProxyDialog(
    state: SettingsUiState,
    onSave: (Boolean, String, Int, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var enabled by remember { mutableStateOf(state.proxyEnabled) }
    var host by remember { mutableStateOf(state.proxyHost) }
    var port by remember { mutableStateOf(state.proxyPort.toString()) }
    var type by remember { mutableIntStateOf(state.proxyType) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Proxy") },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Use proxy", Modifier.weight(1f))
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = type == 1, onClick = { type = 1 }, label = { Text("SOCKS5") })
                    FilterChip(selected = type == 0, onClick = { type = 0 }, label = { Text("HTTP") })
                }
                OutlinedTextField(host, { host = it }, label = { Text("Host") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    port, { port = it.filter(Char::isDigit).take(5) }, label = { Text("Port") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(enabled, host, port.toIntOrNull()?.coerceIn(1, 65535) ?: 1080, type) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun SpeedLimitDialog(title: String, current: Int, onSave: (Int) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(if (current == 0) "" else current.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    text, { text = it.filter(Char::isDigit).take(7) }, label = { Text("KB/s (empty = unlimited)") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "∞", 512 to "512K", 2048 to "2M", 10240 to "10M").forEach { (v, label) ->
                        AssistChip(onClick = { text = if (v == 0) "" else v.toString() }, label = { Text(label) })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(text.toIntOrNull() ?: 0) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// Rows
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

/** Android kills background downloads aggressively unless the app is exempt from battery optimization. */
@SuppressLint("BatteryLife")
@Composable
private fun BatteryOptimizationRow() {
    val context = LocalContext.current
    val pm = context.getSystemService(PowerManager::class.java)
    var exempt by remember { mutableStateOf(pm?.isIgnoringBatteryOptimizations(context.packageName) == true) }
    SettingsRow(
        "Run in background without limits",
        if (exempt) "Allowed — downloads won't be stopped by battery saver" else "Tap to allow, so Android doesn't stop downloads when the screen is off",
        Icons.Default.BatteryChargingFull,
    ) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure {
            runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        exempt = pm?.isIgnoringBatteryOptimizations(context.packageName) == true
    }
}

@Composable
private fun SectionHeader(title: String, icon: ImageVector) {
    val colors = DDThemeColors.current
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = colors.accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = colors.materialScheme.onBackground, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SettingsToggle(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = DDThemeColors.current
    Row(
        Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }.padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.materialScheme.onBackground, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textTertiary)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked, onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = colors.accent, checkedThumbColor = colors.onAccent),
        )
    }
}

@Composable
private fun SettingsRow(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    val colors = DDThemeColors.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.materialScheme.onBackground, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textTertiary)
        }
        Spacer(Modifier.width(12.dp))
        Icon(icon, null, tint = colors.textSecondary)
    }
}

@Composable
private fun SettingsSlider(title: String, value: Int, min: Int, max: Int, step: Int = 1, onValueChange: (Int) -> Unit) {
    val colors = DDThemeColors.current
    var local by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.materialScheme.onBackground, fontWeight = FontWeight.Medium)
            Text("${local.toInt()}", style = MaterialTheme.typography.titleSmall, color = colors.accent, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = local,
            onValueChange = { local = it },
            onValueChangeFinished = { onValueChange(local.toInt()) },
            valueRange = min.toFloat()..max.toFloat(),
            steps = ((max - min) / step - 1).coerceAtLeast(0),
            colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent),
        )
    }
}

@Composable
private fun SettingsSegment(title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val colors = DDThemeColors.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = colors.materialScheme.onBackground, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.materialScheme.surface)) {
            options.forEachIndexed { i, opt ->
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                        .background(if (i == selected) colors.accent else colors.materialScheme.surface)
                        .clickable { onSelect(i) }.padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        opt, style = MaterialTheme.typography.labelMedium,
                        color = if (i == selected) colors.onAccent else colors.textSecondary,
                        fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsButton(title: String, icon: ImageVector, onClick: () -> Unit) {
    val colors = DDThemeColors.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = colors.materialScheme.error, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, color = colors.materialScheme.error, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ThemePreviewCard(theme: DDTheme, isSelected: Boolean, onClick: () -> Unit) {
    val scheme = theme.toColorScheme()
    Box(
        Modifier.width(100.dp).height(130.dp).clip(RoundedCornerShape(16.dp))
            .background(scheme.materialScheme.background)
            .then(if (isSelected) Modifier.border(2.dp, scheme.accent, RoundedCornerShape(16.dp)) else Modifier)
            .clickable(onClick = onClick).padding(10.dp),
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(20.dp).clip(RoundedCornerShape(6.dp)).background(scheme.materialScheme.surface))
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth(0.7f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(scheme.accent))
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth(0.5f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(scheme.textSecondary.copy(alpha = 0.3f)))
            Spacer(Modifier.weight(1f))
            Text(theme.displayName, style = MaterialTheme.typography.labelSmall, color = scheme.materialScheme.onBackground, fontWeight = FontWeight.Medium)
            if (isSelected) Text("Active", style = MaterialTheme.typography.labelSmall, color = scheme.accent, fontWeight = FontWeight.Bold)
        }
    }
}
