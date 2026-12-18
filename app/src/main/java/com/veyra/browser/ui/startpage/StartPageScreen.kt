package com.veyra.browser.ui.startpage

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.veyra.browser.R
import com.veyra.browser.rust.BookmarkItem
import com.veyra.browser.rust.BrowserSettings
import com.veyra.browser.rust.HistoryItem
import com.veyra.browser.rust.QuickNote
import com.veyra.browser.rust.ReadingListItem
import com.veyra.browser.rust.SearchEngine
import com.veyra.browser.rust.ShortcutItem
import com.veyra.browser.rust.VeyraNative
import com.veyra.browser.rust.WeatherData
import com.veyra.browser.ui.ActivePanel
import com.veyra.browser.ui.theme.AdaptivePrimaryButton
import com.veyra.browser.ui.theme.HudPillButton
import com.veyra.browser.ui.theme.LiquidGlassBox
import com.veyra.browser.ui.theme.SearchEngineIcon
import com.veyra.browser.ui.theme.SiteFavicon
import com.veyra.browser.ui.theme.LiquidGlassRole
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
    favicons: Map<String, android.graphics.Bitmap> = emptyMap(),
    shortcuts: List<ShortcutItem>,
    frequentlyVisited: List<HistoryItem>,
    recentlyVisited: List<HistoryItem>,
    bookmarks: List<BookmarkItem>,
    readingListCount: Int,
    notesCount: Int,
    hasLastSession: Boolean,
    weather: WeatherData?,
    totalBlocked: Pair<Long, Long>,
    suggestions: List<String>,
    historySuggestions: List<HistoryItem>,
    focusSearchTrigger: Int,
    onSearchFocused: () -> Unit,
    onQueryChanged: (String) -> Unit,
    onNavigate: (String) -> Unit,
    onSelectSearchEngine: (SearchEngine) -> Unit,
    onRefreshWeather: (String) -> Unit,
    onAddShortcut: (title: String, url: String, colorHex: Long) -> Unit,
    onDeleteShortcut: (ShortcutItem) -> Unit,
    onOpenPanel: (ActivePanel) -> Unit,
    onOpenPrivateTab: () -> Unit,
    onRestoreLastSession: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVeyraPalette.current
    val keyboard = LocalSoftwareKeyboardController.current
    val searchFocusRequester = remember { FocusRequester() }

    var searchText by remember { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }
    var engineMenuExpanded by remember { mutableStateOf(false) }
    var showAddShortcutDialog by remember { mutableStateOf(false) }
    var showWeatherCityDialog by remember { mutableStateOf(false) }
    var shortcutToDelete by remember { mutableStateOf<ShortcutItem?>(null) }

    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    LaunchedEffect(focusSearchTrigger) {
        if (focusSearchTrigger > 0) {
            runCatching {
                searchFocusRequester.requestFocus()
                keyboard?.show()
            }
        }
    }

    fun submitSearch(raw: String = searchText) {
        val q = raw.trim()
        if (q.isEmpty()) return
        searchText = ""
        keyboard?.hide()
        onNavigate(q)
    }

    Box(modifier = modifier.fillMaxSize()) {
        StartPageBackground(config = settings.background, isPrivate = isPrivate)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Unified Cryogenic-style Frosted HUD Header (Brand + Clock/Weather)
            item {
                LiquidGlassBox(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.veyra_logo),
                                contentDescription = "VEYRA Logo",
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "VEYRA",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        letterSpacing = 2.5.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = when {
                                        isPrivate -> "Private Session"
                                        settings.widgets.customGreeting.isNotBlank() -> settings.widgets.customGreeting
                                        else -> "Beyond Browsing."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isPrivate) palette.privateAccent else palette.accentPrimary
                                )
                            }
                        }

                        if (settings.widgets.showClock || settings.widgets.showWeather) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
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
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = timeFmt.format(Date(nowMs)),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = palette.textPrimary
                                        )
                                        Text(
                                            text = dateFmt.format(Date(nowMs)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textSecondary
                                        )
                                    }
                                }

                                if (settings.widgets.showWeather) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color.Black.copy(alpha = 0.28f))
                                            .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
                                            .clickable { showWeatherCityDialog = true }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (weather != null) "${weather.iconSymbol} ${weather.temperatureC.toInt()}°"
                                            else "✦ Weather",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.textPrimary
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = "Refresh weather",
                                            tint = palette.accentPrimary,
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clickable { onRefreshWeather(settings.widgets.weatherCity) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Quick-Access HUD Pills Row (Background-matched active pill + crisp dark frosted pills)
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        HudPillButton(
                            label = "Background",
                            icon = Icons.Rounded.Wallpaper,
                            selected = true,
                            onClick = { onOpenPanel(ActivePanel.BACKGROUND_CUSTOMIZER) }
                        )
                    }
                    item {
                        HudPillButton(
                            label = "Themes",
                            icon = Icons.Rounded.Palette,
                            onClick = { onOpenPanel(ActivePanel.THEME_STUDIO) }
                        )
                    }
                    item {
                        HudPillButton(
                            label = "Extensions",
                            icon = Icons.Rounded.Extension,
                            onClick = { onOpenPanel(ActivePanel.EXTENSIONS) }
                        )
                    }
                    item {
                        HudPillButton(
                            label = "Notes",
                            icon = Icons.Rounded.EditNote,
                            onClick = { onOpenPanel(ActivePanel.QUICK_NOTES) }
                        )
                    }
                    item {
                        HudPillButton(
                            label = "Reading",
                            icon = Icons.Rounded.Bookmarks,
                            onClick = { onOpenPanel(ActivePanel.READING_LIST) }
                        )
                    }
                    item {
                        HudPillButton(
                            label = "Bookmarks",
                            icon = Icons.Rounded.Bookmark,
                            onClick = { onOpenPanel(ActivePanel.BOOKMARKS) }
                        )
                    }
                    item {
                        HudPillButton(
                            label = "History",
                            icon = Icons.Rounded.History,
                            onClick = { onOpenPanel(ActivePanel.HISTORY) }
                        )
                    }
                    item {
                        HudPillButton(
                            label = "Downloads",
                            icon = Icons.Rounded.Download,
                            onClick = { onOpenPanel(ActivePanel.DOWNLOADS) }
                        )
                    }
                    item {
                        HudPillButton(
                            label = "Vault",
                            icon = Icons.Rounded.Key,
                            onClick = { onOpenPanel(ActivePanel.PASSWORDS) }
                        )
                    }
                    item {
                        HudPillButton(
                            label = "Private",
                            icon = Icons.Rounded.VisibilityOff,
                            onClick = onOpenPrivateTab
                        )
                    }
                    item {
                        HudPillButton(
                            label = "Settings",
                            icon = Icons.Rounded.Settings,
                            onClick = { onOpenPanel(ActivePanel.SETTINGS) }
                        )
                    }
                }
            }

            // 3. Single Unified Hero Search Bar + High-Contrast Suggestion List
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LiquidGlassBox(
                        modifier = Modifier.fillMaxWidth(),
                        role = LiquidGlassRole.FOCUS_PLATTER,
                        cornerRadius = 24.dp,
                        elevated = searchFocused,
                        accentGlow = searchFocused
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Search Engine Selector Badge with recognizable Engine Icon
                            Box {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.42f))
                                        .border(1.dp, palette.accentPrimary.copy(alpha = 0.55f), CircleShape)
                                        .clickable { engineMenuExpanded = true }
                                        .padding(horizontal = 7.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SearchEngineIcon(engine = settings.activeSearchEngine, size = 20.dp)
                                }
                                DropdownMenu(
                                    expanded = engineMenuExpanded,
                                    onDismissRequest = { engineMenuExpanded = false }
                                ) {
                                    settings.allSearchEngines.forEach { eng ->
                                        DropdownMenuItem(
                                            leadingIcon = { SearchEngineIcon(engine = eng, size = 20.dp) },
                                            text = { Text(eng.name) },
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
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(
                                        onSearch = { submitSearch() },
                                        onGo = { submitSearch() },
                                        onDone = { submitSearch() },
                                        onSend = { submitSearch() }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(searchFocusRequester)
                                        .onFocusChanged { state ->
                                            searchFocused = state.isFocused
                                            if (state.isFocused) onSearchFocused()
                                        }
                                        .onPreviewKeyEvent { event ->
                                            if ((event.key == Key.Enter || event.key == Key.NumPadEnter) &&
                                                event.type == KeyEventType.KeyUp
                                            ) {
                                                submitSearch()
                                                true
                                            } else {
                                                false
                                            }
                                        }
                                )
                            }

                            if (searchText.isNotEmpty()) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = palette.textSecondary,
                                    modifier = Modifier
                                        .padding(horizontal = 6.dp)
                                        .size(18.dp)
                                        .clickable {
                                            searchText = ""
                                            onQueryChanged("")
                                        }
                                )
                            }

                            Spacer(modifier = Modifier.width(4.dp))

                            AdaptivePrimaryButton(
                                label = "Go",
                                icon = Icons.Rounded.Search,
                                onClick = { submitSearch() },
                                cornerRadius = 20.dp
                            )
                        }
                    }

                    // Single opaque-frosted suggestion card (only when StartPage search has text)
                    if (searchText.isNotBlank() && (suggestions.isNotEmpty() || historySuggestions.isNotEmpty())) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.surfaceSolid.copy(alpha = 0.96f))
                                .border(1.dp, palette.accentPrimary.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                .padding(vertical = 4.dp)
                        ) {
                            historySuggestions.take(3).forEachIndexed { idx, h ->
                                if (idx > 0) HorizontalDivider(color = palette.hairline, thickness = 0.5.dp)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { submitSearch(h.url) }
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SiteFavicon(
                                        url = h.url,
                                        title = h.title,
                                        faviconUrl = h.faviconUrl,
                                        cachedBitmap = favicons[VeyraNative.extractHost(h.url)],
                                        size = 22.dp,
                                        cornerRadius = 6.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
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
                            suggestions.take(5).forEachIndexed { idx, sug ->
                                if (idx > 0 || historySuggestions.isNotEmpty()) {
                                    HorizontalDivider(color = palette.hairline, thickness = 0.5.dp)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { submitSearch(sug) }
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SearchEngineIcon(
                                        engine = settings.activeSearchEngine,
                                        size = 18.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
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

            // 4. Shortcuts Panel (1 container layer — no nested card-inside-card slop)
            if (settings.widgets.showShortcuts) {
                item {
                    LiquidGlassBox(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Shortcuts", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                Text("Hold to edit", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                            }

                            val rows = (shortcuts.map { it as ShortcutItem? } + listOf(null)).chunked(4)
                            rows.forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowItems.forEach { item ->
                                        if (item == null) {
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable { showAddShortcutDialog = true }
                                                    .padding(vertical = 8.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(palette.accentPrimary),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.Add,
                                                        contentDescription = "Add shortcut",
                                                        tint = palette.onAccent,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = "Add",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.textSecondary
                                                )
                                            }
                                        } else {
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .combinedClickable(
                                                        onClick = { onNavigate(item.url) },
                                                        onLongClick = { shortcutToDelete = item }
                                                    )
                                                    .padding(vertical = 8.dp, horizontal = 2.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                SiteFavicon(
                                                    url = item.url,
                                                    title = item.title,
                                                    faviconUrl = item.faviconUrl,
                                                    cachedBitmap = favicons[VeyraNative.extractHost(item.url)],
                                                    size = 40.dp,
                                                    cornerRadius = 12.dp,
                                                    accentOverride = Color(item.colorHex)
                                                )
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = item.title,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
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
            }

            // 5. Privacy Shield & Session / Reading / Notes Strip
            if (settings.widgets.showPrivacyStats || hasLastSession || settings.widgets.showReadingListCard || settings.widgets.showQuickNotesCard) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (hasLastSession && !isPrivate) {
                            LiquidGlassBox(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 18.dp,
                                onClick = onRestoreLastSession
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Restore Previous Session", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                    Text("Open tabs", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = palette.accentPrimary)
                                }
                            }
                        }

                        if (settings.widgets.showReadingListCard || settings.widgets.showQuickNotesCard) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (settings.widgets.showReadingListCard) {
                                    LiquidGlassBox(
                                        modifier = Modifier.weight(1f),
                                        cornerRadius = 18.dp,
                                        onClick = { onOpenPanel(ActivePanel.READING_LIST) }
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Text("Reading List", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                            Text("$readingListCount saved", style = MaterialTheme.typography.labelSmall, color = palette.accentSecondary)
                                        }
                                    }
                                }
                                if (settings.widgets.showQuickNotesCard) {
                                    LiquidGlassBox(
                                        modifier = Modifier.weight(1f),
                                        cornerRadius = 18.dp,
                                        onClick = { onOpenPanel(ActivePanel.QUICK_NOTES) }
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Text("Quick Notes", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                            Text("$notesCount notes", style = MaterialTheme.typography.labelSmall, color = palette.accentPrimary)
                                        }
                                    }
                                }
                            }
                        }

                        if (settings.widgets.showPrivacyStats) {
                            LiquidGlassBox(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 18.dp,
                                onClick = { onOpenPanel(ActivePanel.SETTINGS) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.Shield,
                                            contentDescription = null,
                                            tint = palette.accentPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = "Shield Active",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = palette.textPrimary
                                        )
                                    }
                                    Text(
                                        text = "${totalBlocked.first} ads · ${totalBlocked.second} trackers blocked",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6. Bookmarks & Recent/Frequent Activity (Unified single-layer list — no repeated card-on-card)
            val showBm = settings.widgets.showBookmarks && settings.showBookmarksOnStartPage && bookmarks.isNotEmpty()
            val showFreq = !isPrivate && settings.widgets.showFrequentlyVisited && frequentlyVisited.isNotEmpty()
            val showRecent = !isPrivate && settings.widgets.showRecentlyVisited && recentlyVisited.isNotEmpty()

            if (showBm || showFreq || showRecent) {
                item {
                    LiquidGlassBox(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (showBm) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Bookmarks", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                    Text(
                                        text = "See all >",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.accentPrimary,
                                        modifier = Modifier.clickable { onOpenPanel(ActivePanel.BOOKMARKS) }
                                    )
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(bookmarks.take(10), key = { "bm_${it.id}" }) { bm ->
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color.Black.copy(alpha = 0.28f))
                                                .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
                                                .clickable { onNavigate(bm.url) }
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            SiteFavicon(
                                                url = bm.url,
                                                title = bm.title,
                                                faviconUrl = bm.faviconUrl,
                                                cachedBitmap = favicons[VeyraNative.extractHost(bm.url)],
                                                size = 18.dp,
                                                cornerRadius = 5.dp
                                            )
                                            Spacer(modifier = Modifier.width(7.dp))
                                            Text(
                                                text = bm.title,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            if (showFreq) {
                                if (showBm) HorizontalDivider(color = palette.hairline, thickness = 0.5.dp)
                                Text("Frequently Visited", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(frequentlyVisited, key = { "freq_${it.id}" }) { entry ->
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color.Black.copy(alpha = 0.28f))
                                                .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
                                                .clickable { onNavigate(entry.url) }
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            SiteFavicon(
                                                url = entry.url,
                                                title = entry.title,
                                                faviconUrl = entry.faviconUrl,
                                                cachedBitmap = favicons[VeyraNative.extractHost(entry.url)],
                                                size = 18.dp,
                                                cornerRadius = 5.dp
                                            )
                                            Spacer(modifier = Modifier.width(7.dp))
                                            Text(
                                                text = entry.title,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "${entry.visitCount}×",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.accentPrimary
                                            )
                                        }
                                    }
                                }
                            }

                            if (showRecent) {
                                if (showBm || showFreq) HorizontalDivider(color = palette.hairline, thickness = 0.5.dp)
                                Text("Recently Visited", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                Column {
                                    recentlyVisited.take(5).forEachIndexed { idx, entry ->
                                        if (idx > 0) HorizontalDivider(color = palette.hairline, thickness = 0.5.dp)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onNavigate(entry.url) }
                                                .padding(vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            SiteFavicon(
                                                url = entry.url,
                                                title = entry.title,
                                                faviconUrl = entry.faviconUrl,
                                                cachedBitmap = favicons[VeyraNative.extractHost(entry.url)],
                                                size = 28.dp,
                                                cornerRadius = 8.dp
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                                Text(
                                                    text = entry.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = palette.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = VeyraNative.formatDisplayHost(entry.url),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.textMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = "Open",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = palette.accentPrimary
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
                onAddShortcut(title, url, palette.accentPrimary.toArgb().toLong())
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
