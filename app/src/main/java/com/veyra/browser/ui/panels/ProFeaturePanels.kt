package com.veyra.browser.ui.panels

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.veyra.browser.rust.AddressBarPosition
import com.veyra.browser.rust.BrowserExtension
import com.veyra.browser.rust.BrowserSettings
import com.veyra.browser.rust.CustomThemePreset
import com.veyra.browser.rust.QrMatrix
import com.veyra.browser.rust.QuickNote
import com.veyra.browser.rust.ReadingListItem
import com.veyra.browser.rust.VeyraNative
import com.veyra.browser.ui.theme.AdaptivePrimaryButton
import com.veyra.browser.ui.theme.LiquidGlassBox
import com.veyra.browser.ui.theme.LocalVeyraPalette
import com.veyra.browser.ui.theme.SiteFavicon
import java.io.File
import java.io.FileOutputStream

// 1. Extension Support & Manager (inspired by Image 4)
@Composable
fun ExtensionsScreen(
    extensions: List<BrowserExtension>,
    onInstall: (String) -> Unit,
    onToggle: (String) -> Unit,
    onUninstall: (String) -> Unit,
    onAddCustom: (name: String, desc: String, host: String, js: String, css: String) -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    var showCustomDialog by remember { mutableStateOf(false) }

    PanelScaffold(
        title = "Extensions",
        onClose = onClose,
        actions = {
            IconButton(onClick = { showCustomDialog = true }) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Userscript Extension", tint = palette.accentPrimary)
            }
        }
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Text(
                    text = "Extensions execute real CSS & JS content scripts inside WebView pages.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }

            items(extensions, key = { it.id }) { ext ->
                LiquidGlassBox(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    elevated = ext.installed && ext.enabled,
                    accentGlow = ext.installed && ext.enabled
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.accentPrimary.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Extension, contentDescription = null, tint = palette.accentPrimary)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ext.name, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                Text(
                                    text = "${ext.author} · v${ext.version} · ★ ${ext.rating}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            }
                            if (!ext.installed) {
                                AdaptivePrimaryButton(
                                    label = "Get",
                                    onClick = { onInstall(ext.id) },
                                    cornerRadius = 14.dp
                                )
                            } else {
                                Switch(checked = ext.enabled, onCheckedChange = { onToggle(ext.id) })
                            }
                        }
                        Text(ext.description, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                        if (ext.installed) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Hosts: ${ext.hostPattern}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accentSecondary
                                )
                                Text(
                                    text = "Remove",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.danger,
                                    modifier = Modifier.clickable { onUninstall(ext.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomDialog) {
        var name by remember { mutableStateOf("") }
        var host by remember { mutableStateOf("*") }
        var css by remember { mutableStateOf("") }
        var js by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            title = { Text("Install Custom Extension") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Extension Name") }, singleLine = true)
                    OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Host pattern (* or domain.com)") }, singleLine = true)
                    OutlinedTextField(value = css, onValueChange = { css = it }, label = { Text("Content CSS (optional)") }, maxLines = 3)
                    OutlinedTextField(value = js, onValueChange = { js = it }, label = { Text("Content JS (optional)") }, maxLines = 3)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        onAddCustom(name, "Custom user extension", host, js, css)
                        showCustomDialog = false
                    }
                }) { Text("Install") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDialog = false }) { Text("Cancel") }
            }
        )
    }
}

// 2. Theme Studio ("Look & Feel", inspired by Image 6)
private val STUDIO_PALETTES = listOf(
    0xFFD95BFFL to 0xFF6B8CFFL,
    0xFF7BE838L to 0xFF22D3EEL,
    0xFFF59E0BL to 0xFFEF4444L,
    0xFF3B82F6L to 0xFF8B5CF6L,
    0xFF2EE59DL to 0xFF19B5FEL,
    0xFFFF4D9EL to 0xFFA259FFL,
    0xFFEF4444L to 0xFFF97316L,
    0xFF06B6D4L to 0xFF3B82F6L,
    0xFFE2E8F0L to 0xFF94A3B8L
)

@Composable
fun ThemeStudioScreen(
    settings: BrowserSettings,
    presets: List<CustomThemePreset>,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onApplyPreset: (String) -> Unit,
    onSavePreset: (
        name: String, primary: Long, secondary: Long, surface: Long,
        intensity: Float, refraction: Float, radius: Float, isDark: Boolean
    ) -> Unit,
    onDeletePreset: (String) -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    var selectedPrimary by remember(settings.customPrimaryArgb) {
        mutableStateOf(settings.customPrimaryArgb ?: palette.accentPrimary.value.toLong())
    }
    var selectedSecondary by remember(settings.customSecondaryArgb) {
        mutableStateOf(settings.customSecondaryArgb ?: palette.accentSecondary.value.toLong())
    }
    var radiusDp by remember(settings.customCornerRadiusDp) { mutableFloatStateOf(settings.customCornerRadiusDp) }
    var showSaveDialog by remember { mutableStateOf(false) }

    PanelScaffold(title = "Theme Studio", onClose = onClose) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Dual-Tone Palette Circles (inspired by Image 6)
            item {
                LiquidGlassBox(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Look & Feel Palettes", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(5),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.height(110.dp)
                        ) {
                            items(STUDIO_PALETTES) { (p, s) ->
                                val active = settings.customPrimaryArgb == p
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(Brush.verticalGradient(listOf(Color(p), Color(s))))
                                        .border(if (active) 2.5.dp else 1.dp, if (active) Color.White else palette.hairline, CircleShape)
                                        .clickable {
                                            selectedPrimary = p
                                            selectedSecondary = s
                                            onUpdateSettings {
                                                it.copy(
                                                    autoMatchBackgroundButtons = false,
                                                    customPrimaryArgb = p,
                                                    customSecondaryArgb = s
                                                )
                                            }
                                        }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Auto-match buttons to wallpaper", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                            Switch(
                                checked = settings.autoMatchBackgroundButtons && settings.customPrimaryArgb == null,
                                onCheckedChange = { checked ->
                                    onUpdateSettings {
                                        it.copy(
                                            autoMatchBackgroundButtons = checked,
                                            customPrimaryArgb = if (checked) null else selectedPrimary,
                                            customSecondaryArgb = if (checked) null else selectedSecondary
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Glass & Toolbar Layout Controls
            item {
                LiquidGlassBox(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Toolbar & Liquid Glass Tuning", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        SliderControl("Glass Density", "${(settings.glassIntensity * 100).toInt()}%", settings.glassIntensity, 0.35f..1f) { v ->
                            onUpdateSettings { it.copy(glassIntensity = v) }
                        }
                        SliderControl("AGSL Edge Refraction", "${(settings.glassRefractionStrength * 100).toInt()}%", settings.glassRefractionStrength, 0f..1f) { v ->
                            onUpdateSettings { it.copy(glassRefractionStrength = v) }
                        }
                        SliderControl("Corner Radius", "${radiusDp.toInt()} dp", radiusDp, 8f..28f) { v ->
                            radiusDp = v
                            onUpdateSettings { it.copy(customCornerRadiusDp = v) }
                        }

                        Text("Toolbar Position", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AddressBarPosition.entries.forEach { pos ->
                                val sel = settings.addressBarPosition == pos
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (sel) palette.accentPrimary else Color.Black.copy(alpha = 0.25f))
                                        .clickable { onUpdateSettings { it.copy(addressBarPosition = pos) } }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(pos.name, style = MaterialTheme.typography.labelMedium, color = if (sel) palette.onAccent else palette.textPrimary)
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Show Sidebar Button", color = palette.textPrimary)
                            Switch(checked = settings.showSidebarButton, onCheckedChange = { v -> onUpdateSettings { it.copy(showSidebarButton = v) } })
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Show Home Button", color = palette.textPrimary)
                            Switch(checked = settings.showHomeButton, onCheckedChange = { v -> onUpdateSettings { it.copy(showHomeButton = v) } })
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Show Forward Button", color = palette.textPrimary)
                            Switch(checked = settings.showForwardButton, onCheckedChange = { v -> onUpdateSettings { it.copy(showForwardButton = v) } })
                        }

                        AdaptivePrimaryButton(
                            label = "Save Current Theme as Preset",
                            onClick = { showSaveDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Saved Presets
            item {
                Text("Saved Theme Presets", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            }
            items(presets, key = { it.id }) { preset ->
                val active = settings.customThemeId == preset.id
                LiquidGlassBox(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    elevated = active,
                    accentGlow = active,
                    onClick = { onApplyPreset(preset.id) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(Color(preset.primaryArgb), Color(preset.secondaryArgb))))
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(preset.name, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text(
                                text = "${if (preset.isDark) "Dark" else "Light"} · Radius ${preset.cornerRadiusDp.toInt()}dp",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                        }
                        if (active) {
                            Text("Active", style = MaterialTheme.typography.labelMedium, color = palette.accentPrimary)
                        }
                        IconButton(onClick = { onDeletePreset(preset.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = palette.textMuted)
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        var presetName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Theme Preset") },
            text = {
                OutlinedTextField(value = presetName, onValueChange = { presetName = it }, label = { Text("Preset Name") }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    onSavePreset(
                        presetName,
                        selectedPrimary,
                        selectedSecondary,
                        0xFF10141B,
                        settings.glassIntensity,
                        settings.glassRefractionStrength,
                        radiusDp,
                        palette.isDark
                    )
                    showSaveDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            }
        )
    }
}

// 3. Reading List
@Composable
fun ReadingListScreen(
    items: List<ReadingListItem>,
    onAddActivePage: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onToggleRead: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    PanelScaffold(
        title = "Reading List",
        onClose = onClose,
        actions = {
            IconButton(onClick = onAddActivePage) {
                Icon(Icons.Rounded.Add, contentDescription = "Save current page", tint = palette.accentPrimary)
            }
        }
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (items.isEmpty()) {
                item {
                    Text("No saved articles yet. Tap + to save the current webpage for later.", color = palette.textMuted, modifier = Modifier.padding(16.dp))
                }
            }
            items(items, key = { it.id }) { item ->
                LiquidGlassBox(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp, onClick = { onOpenUrl(item.url) }) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        SiteFavicon(
                            url = item.url,
                            title = item.title,
                            faviconUrl = item.faviconUrl,
                            size = 28.dp,
                            cornerRadius = 8.dp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(onClick = { onToggleRead(item.id) }) {
                            Icon(
                                imageVector = if (item.isRead) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = "Toggle read",
                                tint = if (item.isRead) palette.success else palette.accentPrimary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    textDecoration = if (item.isRead) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                color = if (item.isRead) palette.textMuted else palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(item.url, style = MaterialTheme.typography.labelSmall, color = palette.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { onDelete(item.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = palette.textMuted)
                        }
                    }
                }
            }
        }
    }
}

// 4. Quick Notes
@Composable
fun QuickNotesScreen(
    notes: List<QuickNote>,
    activePageUrl: String,
    onUpsertNote: (id: Long?, title: String, content: String, attachedUrl: String?, pinned: Boolean) -> Unit,
    onDeleteNote: (Long) -> Unit,
    onOpenUrl: (String) -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    var editingNote by remember { mutableStateOf<QuickNote?>(null) }
    var showNewNoteDialog by remember { mutableStateOf(false) }

    PanelScaffold(
        title = "Quick Notes",
        onClose = onClose,
        actions = {
            IconButton(onClick = { showNewNoteDialog = true }) {
                Icon(Icons.Rounded.Add, contentDescription = "New note", tint = palette.accentPrimary)
            }
        }
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (notes.isEmpty()) {
                item { Text("No notes yet. Tap + to capture ideas or link notes to websites.", color = palette.textMuted, modifier = Modifier.padding(16.dp)) }
            }
            items(notes, key = { it.id }) { note ->
                LiquidGlassBox(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp, onClick = { editingNote = note }) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(note.title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary, modifier = Modifier.weight(1f))
                            IconButton(
                                onClick = { onUpsertNote(note.id, note.title, note.content, note.attachedUrl, !note.pinned) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Rounded.PushPin, contentDescription = "Pin", tint = if (note.pinned) palette.accentPrimary else palette.textMuted, modifier = Modifier.size(17.dp))
                            }
                            IconButton(onClick = { onDeleteNote(note.id) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = palette.textMuted, modifier = Modifier.size(17.dp))
                            }
                        }
                        if (note.content.isNotBlank()) {
                            Text(note.content, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary, maxLines = 4, overflow = TextOverflow.Ellipsis)
                        }
                        note.attachedUrl?.takeIf { it.isNotBlank() }?.let { url ->
                            Text(
                                text = VeyraNative.formatDisplayHost(url),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accentSecondary,
                                modifier = Modifier.clickable { onOpenUrl(url) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewNoteDialog || editingNote != null) {
        val initial = editingNote
        var title by remember(initial) { mutableStateOf(initial?.title ?: "") }
        var body by remember(initial) { mutableStateOf(initial?.content ?: "") }
        var attachCurrent by remember(initial) { mutableStateOf(initial?.attachedUrl != null || activePageUrl.isNotBlank()) }
        AlertDialog(
            onDismissRequest = { showNewNoteDialog = false; editingNote = null },
            title = { Text(if (initial == null) "New Quick Note" else "Edit Note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Note") }, minLines = 3, maxLines = 6)
                    if (activePageUrl.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Attach ${VeyraNative.formatDisplayHost(activePageUrl)}", style = MaterialTheme.typography.labelSmall)
                            Switch(checked = attachCurrent, onCheckedChange = { attachCurrent = it })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val urlToSave = if (attachCurrent) (initial?.attachedUrl ?: activePageUrl.takeIf { it.isNotBlank() }) else null
                    onUpsertNote(initial?.id, title.ifBlank { "Quick Note" }, body, urlToSave, initial?.pinned ?: false)
                    showNewNoteDialog = false
                    editingNote = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showNewNoteDialog = false; editingNote = null }) { Text("Cancel") }
            }
        )
    }
}

// 5. Native Rust QR Code Generator
@Composable
fun QrGeneratorScreen(
    initialUrl: String,
    onGenerateQr: (String) -> QrMatrix?,
    onToast: (String) -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    val context = LocalContext.current
    var inputText by remember { mutableStateOf(initialUrl.ifBlank { "https://github.com/XclassicgRBLX1/Veyra-Browser" }) }
    val qr = remember(inputText) { onGenerateQr(inputText) }

    PanelScaffold(title = "QR Code Generator", onClose = onClose) {
        Column(
            modifier = Modifier.fillMaxSize().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                label = { Text("URL or Text") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Box(
                modifier = Modifier
                    .size(250.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.White)
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ) {
                if (qr != null && qr.size > 0) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cell = size.width / qr.size.toFloat()
                        for (y in 0 until qr.size) {
                            for (x in 0 until qr.size) {
                                if (qr.modules[y * qr.size + x].toInt() == 1) {
                                    drawRect(
                                        color = Color(0xFF0A0D12),
                                        topLeft = Offset(x * cell, y * cell),
                                        size = Size(cell + 0.5f, cell + 0.5f)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Text("Enter a URL to generate QR", color = Color.Gray)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                AdaptivePrimaryButton(
                    label = "Share QR",
                    icon = Icons.Rounded.Share,
                    onClick = {
                        if (qr != null) {
                            runCatching {
                                val bmp = renderQrBitmap(qr, 512)
                                val file = File(context.cacheDir, "veyra_qr.png")
                                FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/png"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(share, "Share QR Code"))
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                )

                LiquidGlassBox(
                    modifier = Modifier.weight(1f),
                    cornerRadius = 24.dp,
                    onClick = {
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cb.setPrimaryClip(ClipData.newPlainText("URL", inputText))
                        onToast("URL copied")
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy URL", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                    }
                }
            }
        }
    }
}

private fun renderQrBitmap(qr: QrMatrix, pxSize: Int): Bitmap {
    val bmp = Bitmap.createBitmap(pxSize, pxSize, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    canvas.drawColor(AndroidColor.WHITE)
    val paint = android.graphics.Paint().apply { color = AndroidColor.BLACK }
    val pad = pxSize * 0.08f
    val cell = (pxSize - pad * 2f) / qr.size.toFloat()
    for (y in 0 until qr.size) {
        for (x in 0 until qr.size) {
            if (qr.modules[y * qr.size + x].toInt() == 1) {
                canvas.drawRect(pad + x * cell, pad + y * cell, pad + (x + 1) * cell, pad + (y + 1) * cell, paint)
            }
        }
    }
    return bmp
}
