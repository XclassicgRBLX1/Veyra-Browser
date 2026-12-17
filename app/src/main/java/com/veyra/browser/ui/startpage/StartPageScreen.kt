package com.veyra.browser.ui.startpage

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.veyra.browser.R
import com.veyra.browser.data.local.BookmarkEntity
import com.veyra.browser.data.local.HistoryEntity
import com.veyra.browser.data.local.ShortcutEntity
import com.veyra.browser.data.model.BrowserSettings
import com.veyra.browser.data.model.SearchEngine
import com.veyra.browser.data.model.WeatherData
import com.veyra.browser.engine.UrlAndSearchUtils
import com.veyra.browser.ui.ActivePanel
import com.veyra.browser.ui.theme.LiquidGlassBox
import com.veyra.browser.ui.theme.LocalVeyraPalette
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StartPageScreen(
    settings: BrowserSettings,
    isPrivate: Boolean,
    shortcuts: List<ShortcutEntity>,
    frequentlyVisited: List<HistoryEntity>,
    recentlyVisited: List<HistoryEntity>,
    bookmarks: List<BookmarkEntity>,
    weather: WeatherData?,
    totalBlocked: Pair<Long, Long>,
    suggestions: List<String>,
    historySuggestions: List<HistoryEntity>,
    onQueryChanged: (String) -> Unit,
    onNavigate: (String) -> Unit,
    onSelectSearchEngine: (SearchEngine) -> Unit,
    onRefreshWeather: (String) -> Unit,
    onAddShortcut: (title: String, url: String, colorHex: Long) -> Unit,
    onDeleteShortcut: (ShortcutEntity) -> Unit,
    onOpenPanel: (ActivePanel) -> Unit,
    onOpenPrivateTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVeyraPalette.current
    var searchText by remember { mutableStateOf("") }
    var engineMenuExpanded by remember { mutableStateOf(false) }
    var showAddShortcutDialog by remember { mutableStateOf(false) }
    var showWeatherCityDialog by remember { mutableStateOf(false) }
    var shortcutToDelete by remember { mutableStateOf<ShortcutEntity?>(null) }

    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        StartPageBackground(config = settings.background, isPrivate = isPrivate)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 28.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Top Brand + Clock & Weather row
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.veyra_logo),
                            contentDescription = "VEYRA Logo",
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "VEYRA",
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontSize = 30.sp,
                                    letterSpacing = 4.sp,
                                    brush = Brush.linearGradient(
                                        listOf(palette.textPrimary, palette.accentPrimary, palette.accentSecondary)
                                    )
                                )
                            )
                            Text(
                                text = if (isPrivate) "Private Browsing · Ephemeral Session" else "Beyond Browsing.",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isPrivate) palette.privateAccent else palette.textSecondary
                            )
                        }
                    }

                    if (settings.widgets.showClock || settings.widgets.showWeather) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (settings.widgets.showClock) {
                                val timeFmt = remember(settings.widgets.use24HourClock) {
                                    SimpleDateFormat(
                                        if (settings.widgets.use24HourClock) "HH:mm" else "h:mm a",
                                        Locale.getDefault()
                                    )
                                }
                                val dateFmt = remember {
                                    SimpleDateFormat("EEE, MMM d", Locale.getDefault())
                                }
                                LiquidGlassBox(
                                    modifier = Modifier.weight(1f),
                                    cornerRadius = 22.dp
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                                        Text(
                                            text = timeFmt.format(Date(nowMs)),
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = palette.textPrimary
                                        )
                                        Text(
                                            text = dateFmt.format(Date(nowMs)),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.textSecondary
                                        )
                                    }
                                }
                            }

                            if (settings.widgets.showWeather) {
                                LiquidGlassBox(
                                    modifier = Modifier.weight(1f),
                                    cornerRadius = 22.dp,
                                    onClick = { showWeatherCityDialog = true }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (weather != null) "${weather.iconSymbol} ${weather.temperatureC.toInt()}°C"
                                                else "✦ Weather",
                                                style = MaterialTheme.typography.titleLarge,
                                                color = palette.textPrimary
                                            )
                                            Text(
                                                text = weather?.let { "${it.city} · ${it.condition}" }
                                                    ?: "${settings.widgets.weatherCity} (tap)",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = palette.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = "Refresh weather",
                                            tint = palette.accentSecondary,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clickable { onRefreshWeather(settings.widgets.weatherCity) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Liquid Glass Search / URL Bar
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LiquidGlassBox(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 28.dp,
                        elevated = true,
                        accentGlow = true
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Search engine selector pill
                            Box {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(palette.accentPrimary.copy(alpha = 0.22f))
                                        .clickable { engineMenuExpanded = true }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = settings.activeSearchEngine.badge,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = palette.textPrimary
                                    )
                                }
                                DropdownMenu(
                                    expanded = engineMenuExpanded,
                                    onDismissRequest = { engineMenuExpanded = false }
                                ) {
                                    settings.allSearchEngines.forEach { eng ->
                                        DropdownMenuItem(
                                            text = { Text("${eng.name} (${eng.badge})") },
                                            onClick = {
                                                engineMenuExpanded = false
                                                onSelectSearchEngine(eng)
                                            }
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Box(modifier = Modifier.weight(1f)) {
                                if (searchText.isEmpty()) {
                                    Text(
                                        text = "Search ${settings.activeSearchEngine.name} or enter URL…",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = palette.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = searchText,
                                    onValueChange = {
                                        searchText = it
                                        onQueryChanged(it)
                                    },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.textPrimary),
                                    cursorBrush = SolidColor(palette.accentPrimary),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                    keyboardActions = KeyboardActions(
                                        onGo = {
                                            if (searchText.isNotBlank()) {
                                                onNavigate(searchText)
                                                searchText = ""
                                            }
                                        }
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(palette.accentPrimary, palette.accentSecondary)
                                        )
                                    )
                                    .clickable {
                                        if (searchText.isNotBlank()) {
                                            onNavigate(searchText)
                                            searchText = ""
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "Search",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // Autocomplete suggestions card
                    if (suggestions.isNotEmpty() || historySuggestions.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LiquidGlassBox(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 20.dp,
                            elevated = true
                        ) {
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                historySuggestions.take(3).forEach { h ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                onNavigate(h.url)
                                                searchText = ""
                                            }
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.History,
                                            contentDescription = null,
                                            tint = palette.accentSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = h.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = h.url,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                suggestions.take(5).forEach { sug ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                onNavigate(sug)
                                                searchText = ""
                                            }
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = null,
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = sug,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Quick-access action strip
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        QuickChip(Icons.Rounded.Wallpaper, "Background") {
                            onOpenPanel(ActivePanel.BACKGROUND_CUSTOMIZER)
                        }
                    }
                    item {
                        QuickChip(Icons.Rounded.Settings, "Settings") {
                            onOpenPanel(ActivePanel.SETTINGS)
                        }
                    }
                    item {
                        QuickChip(Icons.Rounded.Bookmark, "Bookmarks") {
                            onOpenPanel(ActivePanel.BOOKMARKS)
                        }
                    }
                    item {
                        QuickChip(Icons.Rounded.History, "History") {
                            onOpenPanel(ActivePanel.HISTORY)
                        }
                    }
                    item {
                        QuickChip(Icons.Rounded.Download, "Downloads") {
                            onOpenPanel(ActivePanel.DOWNLOADS)
                        }
                    }
                    item {
                        QuickChip(Icons.Rounded.Key, "Passwords") {
                            onOpenPanel(ActivePanel.PASSWORDS)
                        }
                    }
                    item {
                        QuickChip(Icons.Rounded.VisibilityOff, "Private Tab") {
                            onOpenPrivateTab()
                        }
                    }
                }
            }

            // Custom Website Shortcuts
            if (settings.widgets.showShortcuts) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(title = "Shortcuts", trailing = "Long-press to remove")
                        val rows = (shortcuts.map { it as ShortcutEntity? } + listOf(null)).chunked(4)
                        rows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowItems.forEach { item ->
                                    if (item == null) {
                                        LiquidGlassBox(
                                            modifier = Modifier.weight(1f),
                                            cornerRadius = 20.dp,
                                            onClick = { showAddShortcutDialog = true }
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 14.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .clip(CircleShape)
                                                        .background(palette.accentPrimary.copy(alpha = 0.20f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.Add,
                                                        contentDescription = "Add shortcut",
                                                        tint = palette.textPrimary
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = "Add",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = palette.textSecondary
                                                )
                                            }
                                        }
                                    } else {
                                        LiquidGlassBox(
                                            modifier = Modifier
                                                .weight(1f)
                                                .combinedClickable(
                                                    onClick = { onNavigate(item.url) },
                                                    onLongClick = { shortcutToDelete = item }
                                                ),
                                            cornerRadius = 20.dp
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 6.dp, vertical = 14.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(item.colorHex).copy(alpha = 0.28f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = item.title.take(1).uppercase(),
                                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                        color = palette.textPrimary
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = item.title,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = palette.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                                repeat(4 - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // Privacy Shield Stats Widget
            if (settings.widgets.showPrivacyStats) {
                item {
                    LiquidGlassBox(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp,
                        onClick = { onOpenPanel(ActivePanel.SETTINGS) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(palette.success.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = palette.success
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "VEYRA Privacy Shield Active",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "${totalBlocked.first} ads & ${totalBlocked.second} trackers neutralized",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = palette.accentPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Frequently Visited Websites
            if (!isPrivate && settings.widgets.showFrequentlyVisited && frequentlyVisited.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(title = "Frequently Visited")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(frequentlyVisited, key = { "freq_${it.id}" }) { entry ->
                                SiteCard(
                                    title = entry.title,
                                    subtitle = UrlAndSearchUtils.formatDisplayHost(entry.url),
                                    badge = "${entry.visitCount}×",
                                    onClick = { onNavigate(entry.url) }
                                )
                            }
                        }
                    }
                }
            }

            // Bookmarks Strip
            if (settings.widgets.showBookmarks && settings.showBookmarksOnStartPage && bookmarks.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Bookmarks",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "View All",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accentPrimary,
                                modifier = Modifier.clickable { onOpenPanel(ActivePanel.BOOKMARKS) }
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(bookmarks.take(10), key = { "bm_${it.id}" }) { bm ->
                                SiteCard(
                                    title = bm.title,
                                    subtitle = UrlAndSearchUtils.formatDisplayHost(bm.url),
                                    badge = "★",
                                    onClick = { onNavigate(bm.url) }
                                )
                            }
                        }
                    }
                }
            }

            // Recently Visited Websites
            if (!isPrivate && settings.widgets.showRecentlyVisited && recentlyVisited.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(title = "Recently Visited")
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            recentlyVisited.take(5).forEach { entry ->
                                LiquidGlassBox(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = 18.dp,
                                    onClick = { onNavigate(entry.url) }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(palette.accentSecondary.copy(alpha = 0.18f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = UrlAndSearchUtils.formatDisplayHost(entry.url).take(1).uppercase(),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = palette.textPrimary
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = entry.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = entry.url,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddShortcutDialog) {
        AddShortcutDialog(
            onDismiss = { showAddShortcutDialog = false },
            onSave = { title, url ->
                onAddShortcut(title, url, palette.accentPrimary.value.toLong())
                showAddShortcutDialog = false
            }
        )
    }

    shortcutToDelete?.let { sc ->
        AlertDialog(
            onDismissRequest = { shortcutToDelete = null },
            title = { Text("Remove Shortcut") },
            text = { Text("Remove \"${sc.title}\" from your Start Page?") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteShortcut(sc)
                    shortcutToDelete = null
                }) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { shortcutToDelete = null }) { Text("Cancel") }
            }
        )
    }

    if (showWeatherCityDialog) {
        var cityInput by remember { mutableStateOf(settings.widgets.weatherCity) }
        AlertDialog(
            onDismissRequest = { showWeatherCityDialog = false },
            title = { Text("Weather Location") },
            text = {
                OutlinedTextField(
                    value = cityInput,
                    onValueChange = { cityInput = it },
                    label = { Text("City name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (cityInput.isNotBlank()) onRefreshWeather(cityInput.trim())
                    showWeatherCityDialog = false
                }) { Text("Update") }
            },
            dismissButton = {
                TextButton(onClick = { showWeatherCityDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun QuickChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    LiquidGlassBox(cornerRadius = 18.dp, onClick = onClick) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = palette.accentPrimary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = palette.textPrimary
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String, trailing: String? = null) {
    val palette = LocalVeyraPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.textPrimary
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted
            )
        }
    }
}

@Composable
private fun SiteCard(
    title: String,
    subtitle: String,
    badge: String,
    onClick: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    LiquidGlassBox(
        modifier = Modifier.width(148.dp),
        cornerRadius = 20.dp,
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(palette.accentPrimary.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = subtitle.take(1).uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary
                    )
                }
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accentSecondary
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AddShortcutDialog(
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Custom Shortcut") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Name") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Website URL (e.g. github.com)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (url.isNotBlank()) onSave(title.ifBlank { url }, url.trim())
                }
            ) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
