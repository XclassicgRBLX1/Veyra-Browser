package com.veyra.browser.ui.panels

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.veyra.browser.rust.BrowserExtension
import com.veyra.browser.rust.ExtensionExecutionLog
import com.veyra.browser.rust.ExtensionProfile
import com.veyra.browser.ui.theme.LiquidGlassRole
import com.veyra.browser.ui.theme.LocalVeyraPalette
import com.veyra.browser.ui.theme.backdropBlur
import com.veyra.browser.ui.theme.liquidGlass
import kotlinx.coroutines.launch

private val EXT_CYAN = Color(0xFF00E5FF)
private val EXT_BLUE = Color(0xFF3B82F6)
private val EXT_PURPLE = Color(0xFFA855F7)
private val EXT_MIDNIGHT = Color(0xFF05080F)

private enum class ExtensionsSection(val label: String, val icon: ImageVector) {
    MANAGER("Manager", Icons.Rounded.Extension),
    STORE("Store", Icons.Rounded.Storefront),
    PERMISSIONS("Permissions", Icons.Rounded.Security),
    UPDATES("Updates", Icons.Rounded.SystemUpdateAlt),
    DEV_LOGS("Dev & Logs", Icons.Rounded.Terminal)
}

private val STORE_CATEGORIES = listOf(
    "All",
    "Privacy & Security",
    "Productivity",
    "Customization",
    "Media & Video",
    "Developer Tools",
    "Accessibility",
    "Shopping"
)

@Composable
fun ExtensionsScreen(
    extensions: List<BrowserExtension>,
    profiles: List<ExtensionProfile>,
    activeProfileId: String,
    logs: List<ExtensionExecutionLog>,
    developerMode: Boolean,
    onSetDeveloperMode: (Boolean) -> Unit,
    onInstall: (String) -> Unit,
    onToggle: (String) -> Unit,
    onUninstall: (String) -> Unit,
    onUpdateExtension: (String) -> Unit,
    onUpdateAllExtensions: () -> Unit,
    onSetExtensionHosts: (id: String, hostPattern: String, allowedHosts: List<String>) -> Unit,
    onApplyProfile: (String) -> Unit,
    onCreateProfile: (name: String, desc: String) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onClearLogs: () -> Unit,
    onExportExtensionsJson: () -> String,
    onImportExtensionsJson: (String) -> Unit,
    onImportExtensionZip: (Uri, (Boolean, String) -> Unit) -> Unit,
    onAddCustom: (name: String, desc: String, host: String, js: String, css: String, category: String) -> Unit,
    onToast: (String) -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeSection by remember { mutableStateOf(ExtensionsSection.MANAGER) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var selectedExtensionId by remember { mutableStateOf<String?>(null) }
    var showCustomDialog by remember { mutableStateOf(false) }
    var showNewProfileDialog by remember { mutableStateOf(false) }

    val selectedExtension = remember(extensions, selectedExtensionId) {
        selectedExtensionId?.let { id -> extensions.firstOrNull { it.id == id } }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = onExportExtensionsJson()
                runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) } }
                onToast("Extensions backup exported")
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull() ?: ""
                if (json.isNotBlank()) onImportExtensionsJson(json)
            }
        }
    }

    BackHandler(enabled = selectedExtension != null) {
        selectedExtensionId = null
    }

    val installedList = remember(extensions) { extensions.filter { it.installed } }
    val availableList = remember(extensions) { extensions.filterNot { it.installed } }
    val updatesCount = remember(installedList) { installedList.count { it.latestVersion != null } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (palette.liquidGlassEnabled) {
                    Brush.verticalGradient(
                        listOf(EXT_MIDNIGHT, Color(0xFF070D19), Color(0xFF05070E))
                    )
                } else {
                    SolidColor(palette.backgroundBase)
                }
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        if (selectedExtension != null) {
            ExtensionDetailsPage(
                ext = selectedExtension,
                onBack = { selectedExtensionId = null },
                onInstall = { onInstall(selectedExtension.id) },
                onToggle = { onToggle(selectedExtension.id) },
                onUninstall = {
                    onUninstall(selectedExtension.id)
                    selectedExtensionId = null
                },
                onUpdate = { onUpdateExtension(selectedExtension.id) },
                onSaveHosts = { hp, list -> onSetExtensionHosts(selectedExtension.id, hp, list) }
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header: Back + Title + Add Custom Extension CTA
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = EXT_CYAN)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "VEYRA Extensions",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "${installedList.count { it.enabled }} active · ${installedList.size} installed · ${extensions.size} total",
                            style = MaterialTheme.typography.labelSmall,
                            color = EXT_CYAN.copy(alpha = 0.85f)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.horizontalGradient(listOf(EXT_CYAN, EXT_BLUE)))
                            .clickable { showCustomDialog = true }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add Extension", tint = Color(0xFF04101A), modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Add",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF04101A)
                        )
                    }
                }

                // Search Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(Color.Black.copy(alpha = 0.42f))
                        .border(1.dp, EXT_CYAN.copy(alpha = 0.35f), RoundedCornerShape(15.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = EXT_CYAN, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search extensions, publishers, or categories…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                            cursorBrush = SolidColor(EXT_CYAN),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = palette.textMuted,
                            modifier = Modifier.size(18.dp).clickable { searchQuery = "" }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Separate Marketplace vs Manager vs Permissions vs Updates vs Dev & Logs Navigation Strip
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(ExtensionsSection.entries) { section ->
                        val selected = activeSection == section
                        val labelWithBadge = when (section) {
                            ExtensionsSection.MANAGER -> "${section.label} (${installedList.size})"
                            ExtensionsSection.STORE -> "${section.label} (${availableList.size})"
                            ExtensionsSection.UPDATES -> if (updatesCount > 0) "${section.label} ($updatesCount)" else section.label
                            else -> section.label
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) Brush.horizontalGradient(listOf(EXT_CYAN.copy(alpha = 0.24f), EXT_BLUE.copy(alpha = 0.24f)))
                                    else SolidColor(Color.Black.copy(alpha = 0.34f))
                                )
                                .border(
                                    1.dp,
                                    if (selected) EXT_CYAN.copy(alpha = 0.78f) else palette.hairline,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { activeSection = section }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = section.icon,
                                contentDescription = null,
                                tint = if (selected) EXT_CYAN else palette.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = labelWithBadge,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) Color.White else palette.textSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Body Content per Section
                val q = searchQuery.trim().lowercase()
                AnimatedContent(
                    targetState = activeSection,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    modifier = Modifier.weight(1f),
                    label = "ext_section"
                ) { section ->
                    when (section) {
                        ExtensionsSection.MANAGER -> {
                            val filteredInstalled = installedList.filter { ext ->
                                (selectedCategory == "All" || ext.category == selectedCategory) &&
                                    (q.isEmpty() || ext.name.lowercase().contains(q) || ext.description.lowercase().contains(q) || ext.author.lowercase().contains(q))
                            }
                            ExtensionManagerBody(
                                installed = filteredInstalled,
                                profiles = profiles,
                                activeProfileId = activeProfileId,
                                selectedCategory = selectedCategory,
                                onSelectCategory = { selectedCategory = it },
                                onApplyProfile = onApplyProfile,
                                onOpenNewProfileDialog = { showNewProfileDialog = true },
                                onDeleteProfile = onDeleteProfile,
                                onOpenStore = { activeSection = ExtensionsSection.STORE },
                                onOpenDetails = { selectedExtensionId = it.id },
                                onToggle = onToggle,
                                onUninstall = onUninstall
                            )
                        }
                        ExtensionsSection.STORE -> {
                            val storeMatches = extensions.filter { ext ->
                                (selectedCategory == "All" || ext.category == selectedCategory) &&
                                    (q.isEmpty() || ext.name.lowercase().contains(q) || ext.description.lowercase().contains(q) || ext.category.lowercase().contains(q))
                            }
                            ExtensionStoreBody(
                                allMatching = storeMatches,
                                selectedCategory = selectedCategory,
                                onSelectCategory = { selectedCategory = it },
                                onInstall = onInstall,
                                onToggle = onToggle,
                                onOpenDetails = { selectedExtensionId = it.id }
                            )
                        }
                        ExtensionsSection.PERMISSIONS -> {
                            ExtensionPermissionsBody(
                                installed = installedList.filter { q.isEmpty() || it.name.lowercase().contains(q) },
                                onSetHosts = onSetExtensionHosts,
                                onOpenDetails = { selectedExtensionId = it.id }
                            )
                        }
                        ExtensionsSection.UPDATES -> {
                            ExtensionUpdatesBody(
                                installed = installedList,
                                onUpdate = onUpdateExtension,
                                onUpdateAll = onUpdateAllExtensions,
                                onOpenDetails = { selectedExtensionId = it.id }
                            )
                        }
                        ExtensionsSection.DEV_LOGS -> {
                            ExtensionDevAndLogsBody(
                                developerMode = developerMode,
                                logs = logs,
                                onToggleDeveloperMode = onSetDeveloperMode,
                                onOpenCustomInstall = { showCustomDialog = true },
                                onExportBackup = { exportLauncher.launch("veyra_extensions_backup.json") },
                                onImportBackup = { importJsonLauncher.launch(arrayOf("application/json", "*/*")) },
                                onClearLogs = onClearLogs
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCustomDialog) {
        CustomExtensionInstallDialog(
            onDismiss = { showCustomDialog = false },
            onInstallZip = { uri, cb -> onImportExtensionZip(uri, cb) },
            onInstallManual = { name, desc, host, js, css, cat ->
                onAddCustom(name, desc, host, js, css, cat)
                showCustomDialog = false
            }
        )
    }

    if (showNewProfileDialog) {
        var profName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewProfileDialog = false },
            title = { Text("Save Extension Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Snapshots your currently enabled extensions into a one-tap profile.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = profName,
                        onValueChange = { profName = it },
                        label = { Text("Profile Name (e.g. Work Focus)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = profName.isNotBlank(),
                    onClick = {
                        onCreateProfile(profName, "")
                        showNewProfileDialog = false
                    }
                ) { Text("Save Profile") }
            },
            dismissButton = {
                TextButton(onClick = { showNewProfileDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ExtensionManagerBody(
    installed: List<BrowserExtension>,
    profiles: List<ExtensionProfile>,
    activeProfileId: String,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    onApplyProfile: (String) -> Unit,
    onOpenNewProfileDialog: () -> Unit,
    onDeleteProfile: (String) -> Unit,
    onOpenStore: () -> Unit,
    onOpenDetails: (BrowserExtension) -> Unit,
    onToggle: (String) -> Unit,
    onUninstall: (String) -> Unit
) {
    val palette = LocalVeyraPalette.current
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Extension Profiles Bar
        item(key = "profiles_strip") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Extension Profiles", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary)
                    Text(
                        text = "+ Save Current",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = EXT_CYAN,
                        modifier = Modifier.clickable { onOpenNewProfileDialog() }
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(profiles, key = { it.id }) { prof ->
                        val active = prof.id == activeProfileId
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) EXT_PURPLE.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.32f))
                                .border(1.dp, if (active) EXT_PURPLE else palette.hairline, RoundedCornerShape(14.dp))
                                .clickable { onApplyProfile(prof.id) }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Layers, contentDescription = null, tint = if (active) EXT_PURPLE else palette.textMuted, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(prof.name, style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (active) FontWeight.Bold else FontWeight.Medium), color = palette.textPrimary)
                            if (prof.id != "prof_default") {
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(Icons.Rounded.Close, contentDescription = "Delete profile", tint = palette.textMuted, modifier = Modifier.size(13.dp).clickable { onDeleteProfile(prof.id) })
                            }
                        }
                    }
                }
            }
        }

        // Category Filters
        item(key = "mgr_cats") {
            CategoryFilterStrip(selectedCategory = selectedCategory, onSelectCategory = onSelectCategory)
        }

        if (installed.isEmpty()) {
            item(key = "empty_mgr") {
                CyanGlassCard(accentGlow = false, onClick = onOpenStore) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Storefront, contentDescription = null, tint = EXT_CYAN, modifier = Modifier.size(38.dp))
                        Text("No Installed Extensions", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Text(
                            text = "Browse the VEYRA Store to install ad cleanup, Dark Reader, typography, or developer extensions.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.horizontalGradient(listOf(EXT_CYAN, EXT_BLUE)))
                                .padding(horizontal = 16.dp, vertical = 9.dp)
                        ) {
                            Text("Open Extension Store", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = Color(0xFF04101A))
                        }
                    }
                }
            }
        } else {
            items(installed, key = { it.id }) { ext ->
                ExtensionCardItem(
                    ext = ext,
                    isStoreMode = false,
                    onCardClick = { onOpenDetails(ext) },
                    onToggle = { onToggle(ext.id) },
                    onInstall = {},
                    onUninstall = { onUninstall(ext.id) }
                )
            }
        }
    }
}

@Composable
private fun ExtensionStoreBody(
    allMatching: List<BrowserExtension>,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    onInstall: (String) -> Unit,
    onToggle: (String) -> Unit,
    onOpenDetails: (BrowserExtension) -> Unit
) {
    val palette = LocalVeyraPalette.current
    val featured = remember(allMatching) { allMatching.filter { it.featured } }
    val popular = remember(allMatching) { allMatching.filter { it.popular } }
    val recent = remember(allMatching) { allMatching.filter { it.recentlyAdded } }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "store_cats") {
            CategoryFilterStrip(selectedCategory = selectedCategory, onSelectCategory = onSelectCategory)
        }

        if (featured.isNotEmpty() && selectedCategory == "All") {
            item(key = "featured_row") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Featured Extensions", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = EXT_CYAN)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(featured, key = { "feat_${it.id}" }) { ext ->
                            CyanGlassCard(
                                modifier = Modifier.width(260.dp),
                                accentGlow = ext.installed,
                                onClick = { onOpenDetails(ext) }
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        ExtensionGlyphBadge(ext.iconKey, size = 40.dp)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(ext.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${ext.author} · v${ext.version}", style = MaterialTheme.typography.labelSmall, color = EXT_CYAN.copy(alpha = 0.8f), maxLines = 1)
                                        }
                                    }
                                    Text(ext.description, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(ext.category, style = MaterialTheme.typography.labelSmall, color = EXT_PURPLE)
                                        if (!ext.installed) {
                                            StoreGetButton { onInstall(ext.id) }
                                        } else {
                                            Text("Installed", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = palette.success)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (popular.isNotEmpty() && selectedCategory == "All") {
            item(key = "popular_hdr") {
                Text("Popular & Essential", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary)
            }
        }

        items(allMatching, key = { "store_${it.id}" }) { ext ->
            ExtensionCardItem(
                ext = ext,
                isStoreMode = true,
                onCardClick = { onOpenDetails(ext) },
                onToggle = { onToggle(ext.id) },
                onInstall = { onInstall(ext.id) },
                onUninstall = {}
            )
        }

        if (recent.isNotEmpty() && selectedCategory == "All") {
            item(key = "recent_hdr") {
                Text("Recently Added", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = EXT_PURPLE)
            }
            items(recent, key = { "rec_${it.id}" }) { ext ->
                ExtensionCardItem(
                    ext = ext,
                    isStoreMode = true,
                    onCardClick = { onOpenDetails(ext) },
                    onToggle = { onToggle(ext.id) },
                    onInstall = { onInstall(ext.id) },
                    onUninstall = {}
                )
            }
        }
    }
}

@Composable
private fun ExtensionPermissionsBody(
    installed: List<BrowserExtension>,
    onSetHosts: (id: String, hostPattern: String, allowedHosts: List<String>) -> Unit,
    onOpenDetails: (BrowserExtension) -> Unit
) {
    val palette = LocalVeyraPalette.current
    var editingExt by remember { mutableStateOf<BrowserExtension?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text(
                text = "Control exactly which websites each extension can read and modify.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        }
        items(installed, key = { "perm_${it.id}" }) { ext ->
            val allSites = ext.hostPattern.trim() == "*" && ext.allowedHosts.isEmpty()
            CyanGlassCard(accentGlow = !allSites, onClick = { onOpenDetails(ext) }) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ExtensionGlyphBadge(ext.iconKey, size = 36.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ext.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary)
                            Text(
                                text = if (allSites) "Access: All Websites (*)" else "Scoped: ${(ext.allowedHosts + ext.hostPattern).distinct().joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = EXT_CYAN
                            )
                        }
                        TextButton(onClick = { editingExt = ext }) {
                            Text("Edit Hosts", color = EXT_CYAN)
                        }
                    }
                    ext.permissions.forEach { perm ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = EXT_PURPLE, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(perm, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        }
                    }
                }
            }
        }
    }

    editingExt?.let { ext ->
        EditHostAccessDialog(
            ext = ext,
            onDismiss = { editingExt = null },
            onSave = { hp, hosts ->
                onSetHosts(ext.id, hp, hosts)
                editingExt = null
            }
        )
    }
}

@Composable
private fun ExtensionUpdatesBody(
    installed: List<BrowserExtension>,
    onUpdate: (String) -> Unit,
    onUpdateAll: () -> Unit,
    onOpenDetails: (BrowserExtension) -> Unit
) {
    val palette = LocalVeyraPalette.current
    val updatable = installed.filter { it.latestVersion != null }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (updatable.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${updatable.size} Update(s) Ready", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    StoreGetButton(label = "Update All", onClick = onUpdateAll)
                }
            }
            items(updatable, key = { "upd_${it.id}" }) { ext ->
                CyanGlassCard(accentGlow = true, onClick = { onOpenDetails(ext) }) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ExtensionGlyphBadge(ext.iconKey, size = 38.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ext.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary)
                                Text("v${ext.version}  ->  v${ext.latestVersion}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = EXT_CYAN)
                            }
                            StoreGetButton(label = "Update", onClick = { onUpdate(ext.id) })
                        }
                        if (ext.updateNotes.isNotBlank()) {
                            Text(ext.updateNotes, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        }
                    }
                }
            }
        } else {
            item {
                CyanGlassCard {
                    Row(modifier = Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = palette.success, modifier = Modifier.size(28.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("All Extensions Up to Date", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                            Text("Installed VEYRA extension bundles are on their latest verified revisions.", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExtensionDevAndLogsBody(
    developerMode: Boolean,
    logs: List<ExtensionExecutionLog>,
    onToggleDeveloperMode: (Boolean) -> Unit,
    onOpenCustomInstall: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onClearLogs: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            CyanGlassCard(accentGlow = developerMode) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.DeveloperMode, contentDescription = null, tint = EXT_CYAN, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Developer Mode", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary)
                                Text("Test userscripts, ZIP packages & inspect logs", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                            }
                        }
                        Switch(checked = developerMode, onCheckedChange = onToggleDeveloperMode)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.horizontalGradient(listOf(EXT_CYAN, EXT_BLUE)))
                                .clickable { onOpenCustomInstall() }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Install Custom / ZIP", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = Color(0xFF04101A))
                        }
                    }

                    HorizontalDivider(color = palette.hairline, thickness = 0.5.dp)

                    Text("Backup & Restore Extensions", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = palette.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.36f))
                                .border(1.dp, EXT_CYAN.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                .clickable { onExportBackup() }
                                .padding(vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.FileDownload, contentDescription = null, tint = EXT_CYAN, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export JSON", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.36f))
                                .border(1.dp, EXT_PURPLE.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                .clickable { onImportBackup() }
                                .padding(vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.FileUpload, contentDescription = null, tint = EXT_PURPLE, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Import JSON", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                        }
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Execution Logs (${logs.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary)
                if (logs.isNotEmpty()) {
                    Text("Clear", style = MaterialTheme.typography.labelMedium, color = palette.danger, modifier = Modifier.clickable { onClearLogs() })
                }
            }
        }

        if (logs.isEmpty()) {
            item {
                CyanGlassCard {
                    Text(
                        text = "No extension executions logged yet. Visit any webpage with an active extension to inspect status & errors.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(logs, key = { it.id }) { log ->
                val isErr = log.status.equals("Error", ignoreCase = true)
                CyanGlassCard {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isErr) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                            contentDescription = log.status,
                            tint = if (isErr) palette.danger else palette.success,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${log.extensionName} · ${log.host}", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = palette.textPrimary)
                            Text("${log.status}: ${log.message}", style = MaterialTheme.typography.labelSmall, color = if (isErr) palette.danger else palette.textSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExtensionCardItem(
    ext: BrowserExtension,
    isStoreMode: Boolean,
    onCardClick: () -> Unit,
    onToggle: () -> Unit,
    onInstall: () -> Unit,
    onUninstall: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    val active = ext.installed && ext.enabled

    CyanGlassCard(
        accentGlow = active,
        onClick = onCardClick
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Top Section: Icon on left, Name & Publisher, Enable/Disable Switch (or Get) on right
            Row(verticalAlignment = Alignment.CenterVertically) {
                ExtensionGlyphBadge(ext.iconKey, size = 44.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = ext.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (ext.verified) {
                            Spacer(modifier = Modifier.width(5.dp))
                            Icon(Icons.Rounded.Verified, contentDescription = "Verified", tint = EXT_CYAN, modifier = Modifier.size(15.dp))
                        }
                    }
                    Text(
                        text = "${ext.author} · v${ext.version}" + if (ext.latestVersion != null && ext.installed) " (Update v${ext.latestVersion})" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (ext.latestVersion != null && ext.installed) EXT_CYAN else palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                if (isStoreMode && !ext.installed) {
                    StoreGetButton(onClick = onInstall)
                } else {
                    Switch(checked = ext.enabled, onCheckedChange = { onToggle() })
                }
            }

            // Middle Section: Description + Supported websites
            Text(
                text = ext.description,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                MetaChip(
                    icon = Icons.Rounded.Public,
                    text = if (ext.allowedHosts.isNotEmpty()) "${ext.allowedHosts.size} domains" else if (ext.hostPattern == "*") "All Websites (*)" else ext.hostPattern,
                    tint = EXT_CYAN
                )
                MetaChip(icon = Icons.Rounded.Tune, text = ext.category, tint = EXT_PURPLE)
            }

            // Bottom Section: Manage / Details & Remove
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Details & Permissions >",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = EXT_CYAN,
                    modifier = Modifier.clickable { onCardClick() }
                )
                if (ext.installed && !isStoreMode) {
                    Text(
                        text = "Remove",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.danger,
                        modifier = Modifier.clickable { onUninstall() }
                    )
                } else if (ext.installed) {
                    Text(
                        text = if (ext.enabled) "Active" else "Paused",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (ext.enabled) palette.success else palette.textMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun ExtensionDetailsPage(
    ext: BrowserExtension,
    onBack: () -> Unit,
    onInstall: () -> Unit,
    onToggle: () -> Unit,
    onUninstall: () -> Unit,
    onUpdate: () -> Unit,
    onSaveHosts: (String, List<String>) -> Unit
) {
    val palette = LocalVeyraPalette.current
    var showHostsDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = EXT_CYAN)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text("Extension Details", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CyanGlassCard(accentGlow = ext.enabled) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ExtensionGlyphBadge(ext.iconKey, size = 62.dp)
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(ext.name, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary)
                                if (ext.verified) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(Icons.Rounded.Verified, contentDescription = "Verified", tint = EXT_CYAN, modifier = Modifier.size(18.dp))
                                }
                            }
                            Text("${ext.author} · Version ${ext.version}", style = MaterialTheme.typography.bodySmall, color = EXT_CYAN)
                            Text(ext.category, style = MaterialTheme.typography.labelSmall, color = EXT_PURPLE)
                        }
                    }

                    Text(ext.description, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!ext.installed) {
                            StoreGetButton(label = "Install Extension", onClick = onInstall)
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(if (ext.enabled) "Enabled" else "Disabled", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                Spacer(modifier = Modifier.width(10.dp))
                                Switch(checked = ext.enabled, onCheckedChange = { onToggle() })
                            }
                            TextButton(onClick = onUninstall) {
                                Icon(Icons.Rounded.Delete, contentDescription = null, tint = palette.danger, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Remove", color = palette.danger)
                            }
                        }
                    }
                }
            }

            if (ext.installed && ext.latestVersion != null) {
                CyanGlassCard(accentGlow = true) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Update Available: v${ext.latestVersion}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = EXT_CYAN)
                        if (ext.updateNotes.isNotBlank()) {
                            Text(ext.updateNotes, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        }
                        StoreGetButton(label = "Install Update v${ext.latestVersion}", onClick = onUpdate)
                    }
                }
            }

            CyanGlassCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Permissions & Supported Websites", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary)
                        if (ext.installed) {
                            Text("Edit Access", style = MaterialTheme.typography.labelMedium, color = EXT_CYAN, modifier = Modifier.clickable { showHostsDialog = true })
                        }
                    }
                    Text(
                        text = if (ext.allowedHosts.isNotEmpty()) "Allowed websites: ${ext.allowedHosts.joinToString(", ")}" else "Host pattern: ${ext.hostPattern}",
                        style = MaterialTheme.typography.labelMedium,
                        color = EXT_CYAN
                    )
                    ext.permissions.forEach { p ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = palette.success, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(p, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        }
                    }
                }
            }

            CyanGlassCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Privacy Information", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary)
                    Text(ext.privacyNote, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                }
            }
        }
    }

    if (showHostsDialog) {
        EditHostAccessDialog(
            ext = ext,
            onDismiss = { showHostsDialog = false },
            onSave = { hp, list ->
                onSaveHosts(hp, list)
                showHostsDialog = false
            }
        )
    }
}

@Composable
private fun EditHostAccessDialog(
    ext: BrowserExtension,
    onDismiss: () -> Unit,
    onSave: (hostPattern: String, allowedHosts: List<String>) -> Unit
) {
    var allowAll by remember { mutableStateOf(ext.hostPattern.trim() == "*" && ext.allowedHosts.isEmpty()) }
    var hostsInput by remember {
        mutableStateOf(
            if (ext.allowedHosts.isNotEmpty()) ext.allowedHosts.joinToString(", ")
            else if (ext.hostPattern == "*") ""
            else ext.hostPattern
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Website Access · ${ext.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Run on all websites (*)")
                    Switch(checked = allowAll, onCheckedChange = { allowAll = it })
                }
                if (!allowAll) {
                    OutlinedTextField(
                        value = hostsInput,
                        onValueChange = { hostsInput = it },
                        label = { Text("Allowed domains (comma-separated)") },
                        placeholder = { Text("github.com, *.wikipedia.org") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (allowAll) {
                    onSave("*", emptyList())
                } else {
                    val list = hostsInput.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    onSave(list.firstOrNull() ?: "*", list)
                }
            }) { Text("Save Access") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun CustomExtensionInstallDialog(
    onDismiss: () -> Unit,
    onInstallZip: (Uri, (Boolean, String) -> Unit) -> Unit,
    onInstallManual: (name: String, desc: String, host: String, js: String, css: String, category: String) -> Unit
) {
    val palette = LocalVeyraPalette.current
    var name by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("*") }
    var css by remember { mutableStateOf("") }
    var js by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Developer Tools") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isInstalling by remember { mutableStateOf(false) }

    val zipPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            isInstalling = true
            errorMessage = null
            onInstallZip(uri) { ok, msg ->
                isInstalling = false
                if (ok) onDismiss() else errorMessage = msg
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF0A0F1C))
                .border(1.2.dp, Brush.linearGradient(listOf(EXT_CYAN, EXT_PURPLE)), RoundedCornerShape(24.dp))
                .padding(18.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Install Custom Extension", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = palette.textPrimary)
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.textMuted, modifier = Modifier.size(20.dp).clickable { onDismiss() })
            }

            if (isInstalling) {
                LinearProgressIndicator(color = EXT_CYAN, modifier = Modifier.fillMaxWidth())
            }

            // Import from ZIP button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(EXT_CYAN.copy(alpha = 0.14f))
                    .border(1.dp, EXT_CYAN.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .clickable { zipPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*")) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.FolderZip, contentDescription = null, tint = EXT_CYAN, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Import extension from ZIP (.zip)", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = EXT_CYAN)
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it; errorMessage = null },
                label = { Text("Extension Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = host,
                onValueChange = { host = it; errorMessage = null },
                label = { Text("Host Permissions (* or domain.com)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = css,
                onValueChange = { css = it; errorMessage = null },
                label = { Text("CSS Editor (optional)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            if (css.isNotBlank()) {
                SyntaxPreviewBox(title = "CSS Preview", code = highlightCssSyntax(css))
            }

            OutlinedTextField(
                value = js,
                onValueChange = { js = it; errorMessage = null },
                label = { Text("JavaScript Editor (sandboxed IIFE)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            if (js.isNotBlank()) {
                SyntaxPreviewBox(title = "JS Preview", code = highlightJsSyntax(js))
            }

            errorMessage?.let { err ->
                Text(err, style = MaterialTheme.typography.labelMedium, color = palette.danger)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Cancel", color = palette.textSecondary) }
                Spacer(modifier = Modifier.width(8.dp))
                StoreGetButton(label = "Install") {
                    when {
                        name.trim().length < 2 -> errorMessage = "Enter an extension name (min 2 characters)."
                        host.trim().isEmpty() -> errorMessage = "Host permissions cannot be empty (* for all sites)."
                        css.isBlank() && js.isBlank() -> errorMessage = "Provide CSS or JavaScript content, or import a ZIP package."
                        else -> onInstallManual(name.trim(), "Custom sandboxed extension", host.trim(), js, css, category)
                    }
                }
            }
        }
    }
}

@Composable
private fun SyntaxPreviewBox(title: String, code: AnnotatedString) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF04060B))
            .border(0.75.dp, EXT_CYAN.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
            .padding(8.dp)
    ) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = EXT_CYAN)
        Spacer(modifier = Modifier.height(2.dp))
        Text(code, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, maxLines = 4, overflow = TextOverflow.Ellipsis)
    }
}

private fun highlightCssSyntax(src: String): AnnotatedString = buildAnnotatedString {
    append(src)
    addStyle(SpanStyle(color = Color(0xFFE2E8F0)), 0, src.length)
    Regex("([a-zA-Z-]+)(?=\\s*:)").findAll(src).forEach { m ->
        addStyle(SpanStyle(color = EXT_CYAN), m.range.first, m.range.last + 1)
    }
    Regex("!important").findAll(src).forEach { m ->
        addStyle(SpanStyle(color = EXT_PURPLE, fontWeight = FontWeight.Bold), m.range.first, m.range.last + 1)
    }
}

private fun highlightJsSyntax(src: String): AnnotatedString = buildAnnotatedString {
    append(src)
    addStyle(SpanStyle(color = Color(0xFFE2E8F0)), 0, src.length)
    Regex("\\b(const|let|var|function|return|if|else|for|try|catch|document|window)\\b").findAll(src).forEach { m ->
        addStyle(SpanStyle(color = EXT_PURPLE, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
    }
    Regex("(['\"])(.*?)\\1").findAll(src).forEach { m ->
        addStyle(SpanStyle(color = Color(0xFF34E89E)), m.range.first, m.range.last + 1)
    }
}

@Composable
private fun CategoryFilterStrip(
    selectedCategory: String,
    onSelectCategory: (String) -> Unit
) {
    val palette = LocalVeyraPalette.current
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(STORE_CATEGORIES) { cat ->
            val sel = cat == selectedCategory
            Text(
                text = cat,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (sel) Color(0xFF04101A) else palette.textSecondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (sel) Brush.horizontalGradient(listOf(EXT_CYAN, EXT_BLUE)) else SolidColor(Color.Black.copy(alpha = 0.34f)))
                    .border(1.dp, if (sel) Color.Transparent else palette.hairline, RoundedCornerShape(12.dp))
                    .clickable { onSelectCategory(cat) }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
private fun CyanGlassCard(
    modifier: Modifier = Modifier,
    accentGlow: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val palette = LocalVeyraPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !palette.reducedMotion) 0.98f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "ext_card_scale"
    )
    val shape = RoundedCornerShape(18.dp)
    val borderBrush = Brush.linearGradient(
        listOf(
            if (accentGlow) EXT_CYAN.copy(alpha = 0.78f) else EXT_CYAN.copy(alpha = 0.28f),
            if (accentGlow) EXT_PURPLE.copy(alpha = 0.55f) else EXT_BLUE.copy(alpha = 0.16f)
        )
    )
    val bgModifier = if (palette.liquidGlassEnabled) {
        Modifier
            .shadow(if (accentGlow) 12.dp else 4.dp, shape, ambientColor = EXT_CYAN.copy(alpha = 0.2f), spotColor = EXT_BLUE.copy(alpha = 0.25f))
            .clip(shape)
            .background(Color(0xB809101E))
            .border(1.dp, borderBrush, shape)
    } else {
        Modifier
            .clip(shape)
            .background(palette.surfaceSolid)
            .border(1.dp, if (accentGlow) EXT_CYAN else palette.hairline, shape)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .then(bgModifier)
            .then(
                if (onClick != null) Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick) else Modifier
            )
    ) {
        content()
    }
}

@Composable
private fun ExtensionGlyphBadge(iconKey: String, size: androidx.compose.ui.unit.Dp) {
    val icon = when (iconKey) {
        "DarkMode" -> Icons.Rounded.DarkMode
        "Shield" -> Icons.Rounded.Shield
        "Accessibility" -> Icons.Rounded.AccessibilityNew
        "PlayCircle" -> Icons.Rounded.PlayCircle
        "CleaningServices" -> Icons.Rounded.CleaningServices
        "ContentCopy" -> Icons.Rounded.ContentCopy
        "Code" -> Icons.Rounded.Code
        "ShoppingBag" -> Icons.Rounded.ShoppingBag
        else -> Icons.Rounded.Extension
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(Brush.linearGradient(listOf(EXT_CYAN.copy(alpha = 0.24f), EXT_PURPLE.copy(alpha = 0.22f))))
            .border(1.dp, EXT_CYAN.copy(alpha = 0.5f), RoundedCornerShape(size * 0.28f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = EXT_CYAN, modifier = Modifier.size(size * 0.56f))
    }
}

@Composable
private fun StoreGetButton(label: String = "Get", onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.horizontalGradient(listOf(EXT_CYAN, EXT_BLUE)))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = Color(0xFF04101A))
    }
}

@Composable
private fun MetaChip(icon: ImageVector, text: String, tint: Color) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(tint.copy(alpha = 0.12f))
            .border(0.75.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
            .padding(horizontal = 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(12.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
