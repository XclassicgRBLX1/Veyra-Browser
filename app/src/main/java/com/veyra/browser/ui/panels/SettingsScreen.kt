package com.veyra.browser.ui.panels

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.veyra.browser.rust.AccentPreset
import com.veyra.browser.rust.AddressBarPosition
import com.veyra.browser.rust.BrowserSettings
import com.veyra.browser.rust.SearchEngine
import com.veyra.browser.rust.SitePermission
import com.veyra.browser.rust.StartupBehavior
import com.veyra.browser.rust.TabLayoutStyle
import com.veyra.browser.rust.ThemeMode
import com.veyra.browser.ui.ActivePanel
import com.veyra.browser.ui.theme.LiquidGlassBox
import com.veyra.browser.ui.theme.LocalVeyraPalette
import com.veyra.browser.ui.theme.SearchEngineIcon

@Composable
fun SettingsScreen(
    settings: BrowserSettings,
    sitePermissions: List<SitePermission>,
    hasLastSession: Boolean,
    faviconCacheCount: Int = 0,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onAddCustomSearchEngine: (name: String, template: String) -> Unit,
    onDeleteCustomSearchEngine: (id: String) -> Unit,
    onImportEngineIcon: (engineId: String, uri: Uri) -> Unit = { _, _ -> },
    onAutoFetchEngineIcon: (SearchEngine) -> Unit = {},
    onResetEngineIcon: (engineId: String) -> Unit = {},
    onRefreshFavicons: () -> Unit = {},
    onClearFaviconCache: () -> Unit = {},
    onOpenPanel: (ActivePanel) -> Unit,
    onDeleteSitePermission: (SitePermission) -> Unit,
    onClearData: (history: Boolean, cookies: Boolean, cache: Boolean, downloads: Boolean) -> Unit,
    onRestoreSession: () -> Unit,
    onExportBackupJson: () -> String,
    onImportBackupJson: (String) -> Unit,
    onToast: (String) -> Unit,
    onResetSettings: () -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showAddEngineDialog by remember { mutableStateOf(false) }
    var showClearDataDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showSitePermsDialog by remember { mutableStateOf(false) }
    var customHomeText by remember(settings.customHomepageUrl) { mutableStateOf(settings.customHomepageUrl) }
    var greetingText by remember(settings.widgets.customGreeting) { mutableStateOf(settings.widgets.customGreeting) }
    var pickingIconEngineId by remember { mutableStateOf<String?>(null) }

    val engineIconPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val eid = pickingIconEngineId
        if (uri != null && eid != null) {
            onImportEngineIcon(eid, uri)
        }
        pickingIconEngineId = null
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = onExportBackupJson()
                runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) } }
                onToast("VEYRA settings & data exported")
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
                if (!raw.isNullOrBlank()) onImportBackupJson(raw)
            }
        }
    }

    PanelScaffold(title = "VEYRA Settings", onClose = onClose) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // 1. Appearance & Themes
            item {
                SettingsCard("Appearance & Themes") {
                    Text("Theme Mode", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            OptionChip(
                                label = mode.name.lowercase().replaceFirstChar { it.uppercase() },
                                selected = settings.themeMode == mode,
                                modifier = Modifier.weight(1f)
                            ) {
                                onUpdateSettings { it.copy(themeMode = mode) }
                            }
                        }
                    }

                    SettingSwitch("Auto-Match Buttons to Background (Rust)", settings.autoMatchBackgroundButtons) {
                        onUpdateSettings { s -> s.copy(autoMatchBackgroundButtons = it) }
                    }

                    Text("Manual Accent Color (when Auto-Match is off)", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(AccentPreset.entries) { preset ->
                            val selected = settings.accentPreset == preset
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.clickable {
                                    onUpdateSettings { it.copy(accentPreset = preset) }
                                }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(Color(preset.primaryHex), Color(preset.secondaryHex))
                                            )
                                        )
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) palette.textPrimary else Color.Transparent,
                                            shape = CircleShape
                                        )
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(preset.displayName.split(" ").first(), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            }
                        }
                    }

                    SettingSwitch("Enable Liquid Glass UI", settings.liquidGlassEnabled) {
                        onUpdateSettings { s -> s.copy(liquidGlassEnabled = it) }
                    }

                    if (settings.liquidGlassEnabled) {
                        SliderControl(
                            label = "Liquid Glass Density",
                            valueText = "${(settings.glassIntensity * 100).toInt()}%",
                            value = settings.glassIntensity,
                            range = 0.35f..1f
                        ) { v -> onUpdateSettings { it.copy(glassIntensity = v) } }

                        SliderControl(
                            label = "Liquid Glass Refraction (AGSL)",
                            valueText = "${(settings.glassRefractionStrength * 100).toInt()}%",
                            value = settings.glassRefractionStrength,
                            range = 0f..1f
                        ) { v -> onUpdateSettings { it.copy(glassRefractionStrength = v) } }

                        SettingSwitch("Dynamic Glass Shader & Blur", settings.glassBlurEnabled) {
                            onUpdateSettings { s -> s.copy(glassBlurEnabled = it) }
                        }
                    }

                    Text("Address Bar Position", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AddressBarPosition.entries.forEach { pos ->
                            OptionChip(
                                label = pos.name.lowercase().replaceFirstChar { it.uppercase() },
                                selected = settings.addressBarPosition == pos,
                                modifier = Modifier.weight(1f)
                            ) {
                                onUpdateSettings { it.copy(addressBarPosition = pos) }
                            }
                        }
                    }

                    SettingSwitch("Compact Toolbar", settings.compactToolbar) {
                        onUpdateSettings { s -> s.copy(compactToolbar = it) }
                    }
                }
            }

            // 2. Backgrounds & Custom New Tab
            item {
                SettingsCard("Backgrounds & Custom New Tab") {
                    NavActionRow("Theme Studio (Colors, Toolbar & Presets)") {
                        onOpenPanel(ActivePanel.THEME_STUDIO)
                    }
                    NavActionRow("Customize Wallpaper, Video & Blur") {
                        onOpenPanel(ActivePanel.BACKGROUND_CUSTOMIZER)
                    }
                    OutlinedTextField(
                        value = greetingText,
                        onValueChange = {
                            greetingText = it
                            onUpdateSettings { s -> s.copy(widgets = s.widgets.copy(customGreeting = it)) }
                        },
                        label = { Text("Custom New Tab Greeting") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    SettingSwitch("Clock & Date Widget", settings.widgets.showClock) {
                        onUpdateSettings { s -> s.copy(widgets = s.widgets.copy(showClock = it)) }
                    }
                    SettingSwitch("24-Hour Clock", settings.widgets.use24HourClock) {
                        onUpdateSettings { s -> s.copy(widgets = s.widgets.copy(use24HourClock = it)) }
                    }
                    SettingSwitch("Live Weather Widget", settings.widgets.showWeather) {
                        onUpdateSettings { s -> s.copy(widgets = s.widgets.copy(showWeather = it)) }
                    }
                    SettingSwitch("Custom Website Shortcuts", settings.widgets.showShortcuts) {
                        onUpdateSettings { s -> s.copy(widgets = s.widgets.copy(showShortcuts = it)) }
                    }
                    SettingSwitch("Frequently Visited Sites", settings.widgets.showFrequentlyVisited) {
                        onUpdateSettings { s -> s.copy(widgets = s.widgets.copy(showFrequentlyVisited = it)) }
                    }
                    SettingSwitch("Recently Visited Sites", settings.widgets.showRecentlyVisited) {
                        onUpdateSettings { s -> s.copy(widgets = s.widgets.copy(showRecentlyVisited = it)) }
                    }
                    SettingSwitch("Reading List Card", settings.widgets.showReadingListCard) {
                        onUpdateSettings { s -> s.copy(widgets = s.widgets.copy(showReadingListCard = it)) }
                    }
                    SettingSwitch("Quick Notes Card", settings.widgets.showQuickNotesCard) {
                        onUpdateSettings { s -> s.copy(widgets = s.widgets.copy(showQuickNotesCard = it)) }
                    }
                    SettingSwitch("Privacy Shield Stats Card", settings.widgets.showPrivacyStats) {
                        onUpdateSettings { s -> s.copy(widgets = s.widgets.copy(showPrivacyStats = it)) }
                    }
                }
            }

            // 3. Search Engines
            item {
                SettingsCard("Search Engines") {
                    settings.allSearchEngines.forEach { engine ->
                        val selected = engine.id == settings.selectedSearchEngineId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onUpdateSettings { it.copy(selectedSearchEngineId = engine.id) } }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SearchEngineIcon(engine = engine, size = 28.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(engine.name, style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
                                Text(engine.searchUrlTemplate, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                            }
                            if (engine.isCustom) {
                                IconButton(onClick = { onAutoFetchEngineIcon(engine) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Fetch favicon", tint = palette.accentSecondary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = {
                                        pickingIconEngineId = engine.id
                                        engineIconPicker.launch(arrayOf("image/*"))
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Rounded.Image, contentDescription = "Import icon", tint = palette.accentPrimary, modifier = Modifier.size(18.dp))
                                }
                                if (engine.customIconUri != null) {
                                    IconButton(onClick = { onResetEngineIcon(engine.id) }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset icon", tint = palette.textMuted, modifier = Modifier.size(18.dp))
                                    }
                                }
                                IconButton(onClick = { onDeleteCustomSearchEngine(engine.id) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete engine", tint = palette.danger, modifier = Modifier.size(18.dp))
                                }
                            } else if (selected) {
                                Text("Active", style = MaterialTheme.typography.labelMedium, color = palette.accentPrimary)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAddEngineDialog = true }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = palette.accentPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Add Custom Search Engine", style = MaterialTheme.typography.titleMedium, color = palette.accentPrimary)
                    }

                    SettingSwitch("Search Suggestions", settings.searchSuggestionsEnabled) {
                        onUpdateSettings { s -> s.copy(searchSuggestionsEnabled = it) }
                    }
                }
            }

            // 3B. Website Icons & Favicon System
            item {
                SettingsCard("Website Icons & Cache ($faviconCacheCount cached)") {
                    SettingSwitch("Automatic Website Favicons", settings.autoFaviconsEnabled) {
                        onUpdateSettings { s -> s.copy(autoFaviconsEnabled = it) }
                    }
                    Text("Fallback Icon Style", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "rounded_square" to "Square",
                            "circle" to "Circle",
                            "crystal" to "Crystal"
                        ).forEach { (key, label) ->
                            OptionChip(
                                label = label,
                                selected = settings.fallbackIconStyle == key,
                                modifier = Modifier.weight(1f)
                            ) {
                                onUpdateSettings { it.copy(fallbackIconStyle = key) }
                            }
                        }
                    }
                    NavActionRow("Refresh Website Icons") { onRefreshFavicons() }
                    NavActionRow("Clear Favicon Cache") { onClearFaviconCache() }
                }
            }

            // 4. Privacy & Security
            item {
                SettingsCard("Privacy & Security") {
                    SettingSwitch("Built-in Ad Blocker", settings.adBlockEnabled) {
                        onUpdateSettings { s -> s.copy(adBlockEnabled = it) }
                    }
                    SettingSwitch("Tracker Protection", settings.trackerBlockEnabled) {
                        onUpdateSettings { s -> s.copy(trackerBlockEnabled = it) }
                    }
                    SettingSwitch("Pop-up Blocker", settings.popupBlockEnabled) {
                        onUpdateSettings { s -> s.copy(popupBlockEnabled = it) }
                    }
                    SettingSwitch("HTTPS-First Upgrades", settings.httpsFirstEnabled) {
                        onUpdateSettings { s -> s.copy(httpsFirstEnabled = it) }
                    }
                    SettingSwitch("Safe Browsing Protection", settings.safeBrowsingEnabled) {
                        onUpdateSettings { s -> s.copy(safeBrowsingEnabled = it) }
                    }
                    SettingSwitch("Send Do Not Track / GPC", settings.doNotTrackEnabled) {
                        onUpdateSettings { s -> s.copy(doNotTrackEnabled = it) }
                    }
                    SettingSwitch("Block Third-Party Cookies", settings.blockThirdPartyCookies) {
                        onUpdateSettings { s -> s.copy(blockThirdPartyCookies = it) }
                    }
                    SettingSwitch("Autofill Forms & Passwords", settings.autofillEnabled) {
                        onUpdateSettings { s -> s.copy(autofillEnabled = it) }
                    }
                    SettingSwitch("Prompt to Save Passwords", settings.savePasswordsPrompt) {
                        onUpdateSettings { s -> s.copy(savePasswordsPrompt = it) }
                    }
                    SettingSwitch("Clear History on Exit", settings.clearHistoryOnExit) {
                        onUpdateSettings { s -> s.copy(clearHistoryOnExit = it) }
                    }
                    SettingSwitch("Clear Cookies on Exit", settings.clearCookiesOnExit) {
                        onUpdateSettings { s -> s.copy(clearCookiesOnExit = it) }
                    }
                    NavActionRow("Password Vault & Autofill Profile") {
                        onOpenPanel(ActivePanel.PASSWORDS)
                    }
                    NavActionRow("Site Permissions (${sitePermissions.size} sites)") {
                        showSitePermsDialog = true
                    }
                    NavActionRow("Clear Browsing Data Now") {
                        showClearDataDialog = true
                    }
                }
            }

            // 5. Downloads, Import/Export & Extensions
            item {
                SettingsCard("Downloads, Import/Export & Extensions") {
                    SettingSwitch("Warn Before Dangerous Downloads (.apk, .exe)", settings.askBeforeDangerousDownloads) {
                        onUpdateSettings { s -> s.copy(askBeforeDangerousDownloads = it) }
                    }
                    SliderControl(
                        label = "Concurrent Download Queue",
                        valueText = "${settings.maxConcurrentDownloads}",
                        value = settings.maxConcurrentDownloads.toFloat(),
                        range = 1f..5f
                    ) { v -> onUpdateSettings { it.copy(maxConcurrentDownloads = v.toInt()) } }
                    SettingSwitch("Show Bookmarks Strip on Start Page", settings.showBookmarksOnStartPage) {
                        onUpdateSettings { s -> s.copy(showBookmarksOnStartPage = it) }
                    }
                    NavActionRow("Extensions Manager & Store") {
                        onOpenPanel(ActivePanel.EXTENSIONS)
                    }
                    NavActionRow("Manage Bookmarks & HTML Import/Export") {
                        onOpenPanel(ActivePanel.BOOKMARKS)
                    }
                    NavActionRow("Manage Download Queue") {
                        onOpenPanel(ActivePanel.DOWNLOADS)
                    }
                    NavActionRow("Export Full VEYRA Backup (.json)") {
                        exportBackupLauncher.launch("veyra_backup.json")
                    }
                    NavActionRow("Import Full VEYRA Backup (.json)") {
                        importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                    }
                }
            }

            // 6. Startup, Session Restore & Tabs
            item {
                SettingsCard("Startup, Session Restore & Tabs") {
                    if (hasLastSession) {
                        NavActionRow("Restore Previous Session Tabs") {
                            onRestoreSession()
                            onClose()
                        }
                    }
                    Text("On Startup", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            StartupBehavior.START_PAGE to "Start Page",
                            StartupBehavior.RESTORE_TABS to "Restore",
                            StartupBehavior.CUSTOM_URL to "Custom URL"
                        ).forEach { (behavior, label) ->
                            OptionChip(
                                label = label,
                                selected = settings.startupBehavior == behavior,
                                modifier = Modifier.weight(1f)
                            ) {
                                onUpdateSettings { it.copy(startupBehavior = behavior) }
                            }
                        }
                    }

                    if (settings.startupBehavior == StartupBehavior.CUSTOM_URL) {
                        OutlinedTextField(
                            value = customHomeText,
                            onValueChange = {
                                customHomeText = it
                                onUpdateSettings { s -> s.copy(customHomepageUrl = it) }
                            },
                            label = { Text("Startup URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Text("Tab Switcher Layout", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TabLayoutStyle.entries.forEach { style ->
                            OptionChip(
                                label = style.name.lowercase().replaceFirstChar { it.uppercase() },
                                selected = settings.tabLayoutStyle == style,
                                modifier = Modifier.weight(1f)
                            ) {
                                onUpdateSettings { it.copy(tabLayoutStyle = style) }
                            }
                        }
                    }

                    SettingSwitch("Open New Tabs in Background", settings.openNewTabsInBackground) {
                        onUpdateSettings { s -> s.copy(openNewTabsInBackground = it) }
                    }
                    SettingSwitch("Auto-Hibernate Inactive Tabs (>6)", settings.autoHibernateInactiveTabs) {
                        onUpdateSettings { s -> s.copy(autoHibernateInactiveTabs = it) }
                    }
                    SettingSwitch("Confirm Closing All Tabs", settings.confirmCloseAllTabs) {
                        onUpdateSettings { s -> s.copy(confirmCloseAllTabs = it) }
                    }
                }
            }

            // 7. Performance & Accessibility
            item {
                SettingsCard("Performance & Accessibility") {
                    SettingSwitch("Lite Mode (Block Images to Save Data/RAM)", settings.liteModeEnabled) {
                        onUpdateSettings { s -> s.copy(liteModeEnabled = it) }
                    }
                    SettingSwitch("Preload & Cache Pages", settings.preloadPagesEnabled) {
                        onUpdateSettings { s -> s.copy(preloadPagesEnabled = it) }
                    }
                    SettingSwitch("Smooth Scrolling", settings.smoothScrollingEnabled) {
                        onUpdateSettings { s -> s.copy(smoothScrollingEnabled = it) }
                    }
                    SliderControl(
                        label = "Default Page Zoom",
                        valueText = "${settings.defaultZoomPercent}%",
                        value = settings.defaultZoomPercent.toFloat(),
                        range = 50f..200f
                    ) { v ->
                        val snapped = (v / 10f).toInt() * 10
                        onUpdateSettings { it.copy(defaultZoomPercent = snapped) }
                    }
                    SettingSwitch("Force Enable Pinch-to-Zoom", settings.forceEnableZoom) {
                        onUpdateSettings { s -> s.copy(forceEnableZoom = it) }
                    }
                    SettingSwitch("Reduced Motion", settings.reducedMotion) {
                        onUpdateSettings { s -> s.copy(reducedMotion = it) }
                    }
                    SettingSwitch("High-Contrast Glass Surfaces", settings.highContrastGlass) {
                        onUpdateSettings { s -> s.copy(highContrastGlass = it) }
                    }
                }
            }

            // 8. Reset Settings
            item {
                LiquidGlassBox(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 20.dp,
                    onClick = { showResetDialog = true }
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Reset All Settings to Default",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.danger
                        )
                    }
                }
            }
        }
    }

    if (showAddEngineDialog) {
        var name by remember { mutableStateOf("") }
        var template by remember { mutableStateOf("https://search.example.com/?q=%s") }
        AlertDialog(
            onDismissRequest = { showAddEngineDialog = false },
            title = { Text("Add Custom Search Engine") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Engine Name") }, singleLine = true)
                    OutlinedTextField(value = template, onValueChange = { template = it }, label = { Text("Search URL (%s for query)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank() && template.startsWith("http")) {
                        onAddCustomSearchEngine(name.trim(), template.trim())
                        showAddEngineDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddEngineDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showClearDataDialog) {
        var clearHist by remember { mutableStateOf(true) }
        var clearCookies by remember { mutableStateOf(true) }
        var clearCache by remember { mutableStateOf(true) }
        var clearDownloads by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showClearDataDialog = false },
            title = { Text("Clear Browsing Data") },
            text = {
                Column {
                    SettingSwitch("Browsing History", clearHist) { clearHist = it }
                    SettingSwitch("Cookies & Site Data", clearCookies) { clearCookies = it }
                    SettingSwitch("Cached Pages & Files", clearCache) { clearCache = it }
                    SettingSwitch("Download List", clearDownloads) { clearDownloads = it }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onClearData(clearHist, clearCookies, clearCache, clearDownloads)
                    showClearDataDialog = false
                }) { Text("Clear Data", color = palette.danger) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDataDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showSitePermsDialog) {
        AlertDialog(
            onDismissRequest = { showSitePermsDialog = false },
            title = { Text("Configured Site Permissions") },
            text = {
                if (sitePermissions.isEmpty()) {
                    Text("No custom site permissions saved yet. Tap the shield icon in the address bar on any site to customize.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        sitePermissions.take(12).forEach { perm ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(perm.origin, modifier = Modifier.weight(1f))
                                IconButton(onClick = { onDeleteSitePermission(perm) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Reset", tint = palette.danger)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSitePermsDialog = false }) { Text("Done") }
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset Settings?") },
            text = { Text("Restore theme, backgrounds, search engine, privacy, and performance options to factory defaults?") },
            confirmButton = {
                TextButton(onClick = {
                    onResetSettings()
                    showResetDialog = false
                }) { Text("Reset", color = palette.danger) }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    val palette = LocalVeyraPalette.current
    LiquidGlassBox(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = palette.accentPrimary)
            content()
        }
    }
}

@Composable
private fun SettingSwitch(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalVeyraPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f).padding(end = 10.dp)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun OptionChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    LiquidGlassBox(
        modifier = modifier,
        cornerRadius = 16.dp,
        elevated = selected,
        accentGlow = selected,
        onClick = onClick
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) palette.textPrimary else palette.textSecondary
            )
        }
    }
}

@Composable
private fun NavActionRow(label: String, onClick: () -> Unit) {
    val palette = LocalVeyraPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = palette.textSecondary)
    }
}
