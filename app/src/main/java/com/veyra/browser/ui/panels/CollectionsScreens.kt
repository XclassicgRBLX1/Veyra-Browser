package com.veyra.browser.ui.panels

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.veyra.browser.rust.AutofillProfile
import com.veyra.browser.rust.BookmarkItem
import com.veyra.browser.rust.DownloadItem
import com.veyra.browser.rust.DownloadStatus
import com.veyra.browser.rust.HistoryItem
import com.veyra.browser.rust.SavedCredential
import com.veyra.browser.rust.VeyraNative
import com.veyra.browser.ui.theme.AdaptivePrimaryButton
import com.veyra.browser.ui.theme.LiquidGlassBox
import com.veyra.browser.ui.theme.LocalVeyraPalette
import com.veyra.browser.ui.theme.SiteFavicon
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BookmarksScreen(
    bookmarks: List<BookmarkItem>,
    favicons: Map<String, android.graphics.Bitmap> = emptyMap(),
    onOpenUrl: (String) -> Unit,
    onAddBookmark: (title: String, url: String, folder: String) -> Unit,
    onDeleteBookmark: (BookmarkItem) -> Unit,
    onExportHtml: () -> String,
    onImportHtml: (String) -> Unit,
    onToast: (String) -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var selectedFolder by remember { mutableStateOf("All") }
    var showAddDialog by remember { mutableStateOf(false) }

    val folders = remember(bookmarks) {
        listOf("All") + bookmarks.map { it.folder }.distinct().sorted()
    }
    val filtered = remember(bookmarks, query, selectedFolder) {
        bookmarks.filter { bm ->
            val matchFolder = selectedFolder == "All" || bm.folder == selectedFolder
            val matchQuery = query.isBlank() ||
                bm.title.contains(query, ignoreCase = true) ||
                bm.url.contains(query, ignoreCase = true)
            matchFolder && matchQuery
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/html")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val html = onExportHtml()
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(html.toByteArray()) }
                }
                onToast("Bookmarks exported")
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val html = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull() ?: ""
                onImportHtml(html)
            }
        }
    }

    PanelScaffold(
        title = "Bookmarks",
        onClose = onClose,
        actions = {
            IconButton(onClick = { importLauncher.launch(arrayOf("text/html", "*/*")) }) {
                Icon(Icons.Rounded.FileUpload, contentDescription = "Import HTML", tint = palette.textSecondary)
            }
            IconButton(onClick = { exportLauncher.launch("veyra_bookmarks.html") }) {
                Icon(Icons.Rounded.FileDownload, contentDescription = "Export HTML", tint = palette.textSecondary)
            }
            IconButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Rounded.Add, contentDescription = "Add bookmark", tint = palette.accentPrimary)
            }
        }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search bookmarks…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(folders) { folder ->
                    val sel = folder == selectedFolder
                    LiquidGlassBox(
                        cornerRadius = 16.dp,
                        elevated = sel,
                        accentGlow = sel,
                        onClick = { selectedFolder = folder }
                    ) {
                        Text(
                            text = folder,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (sel) palette.textPrimary else palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (filtered.isEmpty()) {
                    item {
                        Text("No bookmarks found.", color = palette.textMuted, modifier = Modifier.padding(16.dp))
                    }
                }
                items(filtered, key = { it.id }) { bm ->
                    LiquidGlassBox(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 18.dp,
                        onClick = { onOpenUrl(bm.url) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SiteFavicon(
                                url = bm.url,
                                title = bm.title,
                                faviconUrl = bm.faviconUrl,
                                cachedBitmap = favicons[VeyraNative.extractHost(bm.url)],
                                size = 32.dp,
                                cornerRadius = 9.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bm.title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(bm.url, style = MaterialTheme.typography.labelSmall, color = palette.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(bm.folder, style = MaterialTheme.typography.labelSmall, color = palette.accentSecondary)
                            }
                            IconButton(onClick = { onDeleteBookmark(bm) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = palette.textMuted)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        var folder by remember { mutableStateOf("General") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("New Bookmark") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("URL") }, singleLine = true)
                    OutlinedTextField(value = folder, onValueChange = { folder = it }, label = { Text("Folder") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (url.isNotBlank()) {
                        val normalized = if (url.contains("://")) url else "https://$url"
                        onAddBookmark(title.ifBlank { normalized }, normalized, folder.ifBlank { "General" })
                        showAddDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun HistoryScreen(
    history: List<HistoryItem>,
    favicons: Map<String, android.graphics.Bitmap> = emptyMap(),
    onOpenUrl: (String) -> Unit,
    onDeleteItem: (HistoryItem) -> Unit,
    onClearHistory: (sinceMs: Long) -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    var query by remember { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    val filtered = remember(history, query) {
        if (query.isBlank()) history
        else history.filter {
            it.title.contains(query, ignoreCase = true) || it.url.contains(query, ignoreCase = true)
        }
    }

    PanelScaffold(
        title = "History",
        onClose = onClose,
        actions = {
            IconButton(onClick = { showClearDialog = true }) {
                Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear history", tint = palette.danger)
            }
        }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search browsing history…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            )
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (filtered.isEmpty()) {
                    item {
                        Text("No browsing history yet.", color = palette.textMuted, modifier = Modifier.padding(16.dp))
                    }
                }
                items(filtered, key = { it.id }) { item ->
                    LiquidGlassBox(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 18.dp,
                        onClick = { onOpenUrl(item.url) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SiteFavicon(
                                url = item.url,
                                title = item.title,
                                faviconUrl = item.faviconUrl,
                                cachedBitmap = favicons[VeyraNative.extractHost(item.url)],
                                size = 32.dp,
                                cornerRadius = 9.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(item.url, style = MaterialTheme.typography.labelSmall, color = palette.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${dateFmt.format(Date(item.lastVisitedAt))} · ${item.visitCount} visits",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accentSecondary
                                )
                            }
                            IconButton(onClick = { onDeleteItem(item) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = palette.textMuted)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear Browsing History") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Choose how much history to erase:")
                    TextButton(onClick = {
                        onClearHistory(System.currentTimeMillis() - 3_600_000L)
                        showClearDialog = false
                    }) { Text("Last Hour") }
                    TextButton(onClick = {
                        onClearHistory(System.currentTimeMillis() - 86_400_000L)
                        showClearDialog = false
                    }) { Text("Last 24 Hours") }
                    TextButton(onClick = {
                        onClearHistory(0L)
                        showClearDialog = false
                    }) { Text("All Time", color = palette.danger) }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun DownloadsScreen(
    downloads: List<DownloadItem>,
    favicons: Map<String, android.graphics.Bitmap> = emptyMap(),
    onStartManualDownload: (String) -> Unit,
    onPauseDownload: (DownloadItem) -> Unit,
    onResumeDownload: (DownloadItem) -> Unit,
    onOpenFile: (DownloadItem) -> Unit,
    onCancelDownload: (DownloadItem) -> Unit,
    onDeleteDownload: (DownloadItem) -> Unit,
    onClearAll: () -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    var linkInput by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    val categories = listOf("All", "Images", "Videos", "Applications", "Archives", "PDFs", "Presentations", "Other")
    val filtered = remember(downloads, selectedCategory) {
        if (selectedCategory == "All") downloads else downloads.filter { it.category == selectedCategory }
    }

    PanelScaffold(
        title = "Download Manager",
        onClose = onClose,
        actions = {
            IconButton(onClick = onClearAll) {
                Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear list", tint = palette.textSecondary)
            }
        }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Link input bar (inspired by Image 5)
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = linkInput,
                    onValueChange = { linkInput = it },
                    placeholder = { Text("Enter a link to download…") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                AdaptivePrimaryButton(
                    label = "Get",
                    icon = Icons.Rounded.FileDownload,
                    onClick = {
                        if (linkInput.isNotBlank()) {
                            onStartManualDownload(linkInput.trim())
                            linkInput = ""
                        }
                    },
                    cornerRadius = 14.dp
                )
            }

            // Category filter strip (Images, Videos, Apps, Archives, PDFs, Presentations)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categories) { cat ->
                    val count = if (cat == "All") downloads.size else downloads.count { it.category == cat }
                    val sel = cat == selectedCategory
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (sel) palette.accentPrimary else Color.Black.copy(alpha = 0.25f))
                            .border(1.dp, if (sel) Color.White.copy(alpha = 0.35f) else palette.hairline, RoundedCornerShape(14.dp))
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (count > 0) "$cat ($count)" else cat,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (sel) palette.onAccent else palette.textPrimary
                        )
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (filtered.isEmpty()) {
                    item { Text("No downloads in \"$selectedCategory\".", color = palette.textMuted, modifier = Modifier.padding(16.dp)) }
                }
                items(filtered, key = { it.id }) { dl ->
                    LiquidGlassBox(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 18.dp,
                        onClick = { if (dl.status == DownloadStatus.COMPLETED) onOpenFile(dl) }
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (dl.url.startsWith("http")) {
                                    SiteFavicon(
                                        url = dl.url,
                                        title = dl.fileName,
                                        cachedBitmap = favicons[VeyraNative.extractHost(dl.url)],
                                        size = 30.dp,
                                        cornerRadius = 8.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dl.fileName, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val speedStr = if (dl.speedBps > 0) " · ${formatBytes(dl.speedBps)}/s" else ""
                                    val etaStr = if (dl.etaSeconds > 0) " · ${dl.etaSeconds}s left" else ""
                                    Text(
                                        text = "${dl.status.name} · ${formatBytes(dl.downloadedBytes)}" +
                                            (if (dl.totalBytes > 0) " / ${formatBytes(dl.totalBytes)}" else "") +
                                            speedStr + etaStr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when (dl.status) {
                                            DownloadStatus.COMPLETED -> palette.success
                                            DownloadStatus.PAUSED -> palette.warning
                                            DownloadStatus.FAILED, DownloadStatus.CANCELLED -> palette.danger
                                            else -> palette.accentPrimary
                                        }
                                    )
                                }
                                when (dl.status) {
                                    DownloadStatus.RUNNING, DownloadStatus.PENDING -> {
                                        IconButton(onClick = { onPauseDownload(dl) }) {
                                            Icon(Icons.Rounded.Pause, contentDescription = "Pause", tint = palette.warning)
                                        }
                                        IconButton(onClick = { onCancelDownload(dl) }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = palette.danger)
                                        }
                                    }
                                    DownloadStatus.PAUSED, DownloadStatus.FAILED -> {
                                        IconButton(onClick = { onResumeDownload(dl) }) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume", tint = palette.accentPrimary)
                                        }
                                        IconButton(onClick = { onDeleteDownload(dl) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = palette.textMuted)
                                        }
                                    }
                                    else -> {
                                        if (dl.status == DownloadStatus.COMPLETED) {
                                            IconButton(onClick = { onOpenFile(dl) }) {
                                                Icon(Icons.Rounded.OpenInNew, contentDescription = "Open", tint = palette.accentPrimary)
                                            }
                                        }
                                        IconButton(onClick = { onDeleteDownload(dl) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = palette.textMuted)
                                        }
                                    }
                                }
                            }

                            if (dl.status == DownloadStatus.RUNNING || dl.status == DownloadStatus.PAUSED) {
                                val progress = if (dl.totalBytes > 0) (dl.downloadedBytes.toFloat() / dl.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                                LinearProgressIndicator(
                                    progress = { progress },
                                    color = palette.accentPrimary,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            // Speed graph sparkline (inspired by Image 5)
                            if (dl.speedHistory.size >= 2) {
                                val maxSpd = dl.speedHistory.maxOrNull()?.coerceAtLeast(1L) ?: 1L
                                Canvas(modifier = Modifier.fillMaxWidth().height(22.dp)) {
                                    val path = Path()
                                    val stepX = size.width / (dl.speedHistory.size - 1).coerceAtLeast(1)
                                    dl.speedHistory.forEachIndexed { idx, spd ->
                                        val x = idx * stepX
                                        val y = size.height - (spd.toFloat() / maxSpd.toFloat()) * size.height * 0.85f
                                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                    }
                                    drawPath(path = path, color = palette.accentSecondary, style = Stroke(width = 2.dp.toPx()))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PasswordManagerScreen(
    credentials: List<SavedCredential>,
    autofillProfile: AutofillProfile,
    onSaveCredential: (origin: String, user: String, pass: String) -> Unit,
    onDeleteCredential: (String) -> Unit,
    onSaveAutofillProfile: (AutofillProfile) -> Unit,
    onToast: (String) -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }
    var revealedIds by remember { mutableStateOf(setOf<String>()) }

    var name by remember(autofillProfile) { mutableStateOf(autofillProfile.fullName) }
    var email by remember(autofillProfile) { mutableStateOf(autofillProfile.email) }
    var phone by remember(autofillProfile) { mutableStateOf(autofillProfile.phone) }
    var address by remember(autofillProfile) { mutableStateOf(autofillProfile.address) }

    fun copyText(label: String, value: String) {
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText(label, value))
        onToast("$label copied")
    }

    PanelScaffold(
        title = "Password Vault & Autofill",
        onClose = onClose,
        actions = {
            IconButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Rounded.Add, contentDescription = "Add password", tint = palette.accentPrimary)
            }
        }
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                LiquidGlassBox(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Autofill Profile (Encrypted)", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        LiquidGlassBox(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 16.dp,
                            accentGlow = true,
                            onClick = {
                                onSaveAutofillProfile(AutofillProfile(name, email, phone, address))
                                onToast("Autofill profile saved")
                            }
                        ) {
                            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                                Text("Save Autofill Profile", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Saved Logins (${credentials.size}) · AES-256 Keystore",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
            }

            if (credentials.isEmpty()) {
                item {
                    Text("No saved credentials yet.", color = palette.textMuted)
                }
            }

            items(credentials, key = { it.id }) { cred ->
                val revealed = cred.id in revealedIds
                LiquidGlassBox(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cred.origin, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text(cred.username, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                            Text(
                                text = if (revealed) cred.password else "••••••••••••",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accentPrimary
                            )
                        }
                        IconButton(onClick = {
                            revealedIds = if (revealed) revealedIds - cred.id else revealedIds + cred.id
                        }) {
                            Icon(
                                imageVector = if (revealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle password",
                                tint = palette.textSecondary
                            )
                        }
                        IconButton(onClick = { copyText("Password", cred.password) }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = palette.accentSecondary)
                        }
                        IconButton(onClick = { onDeleteCredential(cred.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = palette.danger)
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var origin by remember { mutableStateOf("") }
        var username by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Saved Login") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = origin, onValueChange = { origin = it }, label = { Text("Website (e.g. github.com)") }, singleLine = true)
                    OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username / Email") }, singleLine = true)
                    OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Password") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (origin.isNotBlank() && username.isNotBlank() && password.isNotBlank()) {
                        onSaveCredential(origin, username, password)
                        showAddDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
internal fun PanelScaffold(
    title: String,
    onClose: () -> Unit,
    actions: @Composable () -> Unit = {},
    content: @Composable () -> Unit
) {
    val palette = LocalVeyraPalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.backgroundBase)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(top = 20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary)
                    }
                    Text(title, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                }
                Row(verticalAlignment = Alignment.CenterVertically) { actions() }
            }
            Box(modifier = Modifier.weight(1f)) {
                content()
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB")
    var value = bytes.toDouble()
    var idx = 0
    while (value >= 1024 && idx < units.lastIndex) {
        value /= 1024.0
        idx++
    }
    return String.format(Locale.US, "%.1f %s", value, units[idx])
}
