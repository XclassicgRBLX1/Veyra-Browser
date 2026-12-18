package com.veyra.browser.ui.browser

import android.content.Intent
import android.content.res.Configuration
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.veyra.browser.engine.PageTranslator
import com.veyra.browser.rust.AddressBarPosition
import com.veyra.browser.rust.BackgroundConfig
import com.veyra.browser.rust.BrowserTab
import com.veyra.browser.rust.SitePermission
import com.veyra.browser.rust.VeyraNative
import com.veyra.browser.ui.ActivePanel
import com.veyra.browser.ui.BrowserViewModel
import com.veyra.browser.ui.panels.BackgroundCustomizerScreen
import com.veyra.browser.ui.panels.BookmarksScreen
import com.veyra.browser.ui.panels.DevToolsSheet
import com.veyra.browser.ui.panels.DownloadsScreen
import com.veyra.browser.ui.panels.ExtensionsScreen
import com.veyra.browser.ui.panels.HistoryScreen
import com.veyra.browser.ui.panels.PasswordManagerScreen
import com.veyra.browser.ui.panels.QrGeneratorScreen
import com.veyra.browser.ui.panels.QuickNotesScreen
import com.veyra.browser.ui.panels.ReadingListScreen
import com.veyra.browser.ui.panels.SettingsScreen
import com.veyra.browser.ui.panels.SiteShieldSheet
import com.veyra.browser.ui.panels.ThemeStudioScreen
import com.veyra.browser.ui.startpage.StartPageScreen
import com.veyra.browser.ui.theme.AdaptivePrimaryButton
import com.veyra.browser.ui.theme.LiquidGlassBox
import com.veyra.browser.ui.theme.LiquidGlassRole
import com.veyra.browser.ui.theme.LiquidLoadingBar
import com.veyra.browser.ui.theme.LocalVeyraPalette
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    vm: BrowserViewModel,
    focusAddressTrigger: Int
) {
    val palette = LocalVeyraPalette.current
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val snap by vm.snapshot.collectAsState()
    val settings = snap.settings
    val tabs = snap.tabs
    val activeTab = snap.activeTab
    val secondaryTab = snap.secondarySplitTab
    val focusedTab = snap.focusedTab
    val split = snap.splitScreen

    val thumbnails by vm.thumbnails.collectAsState()
    val activePanel by vm.activePanel.collectAsState()
    val sidebarOpen by vm.sidebarOpen.collectAsState()
    val isFullscreen by vm.isFullscreen.collectAsState()
    val isInPipMode by vm.isInPipMode.collectAsState()
    val customVideoView by vm.customVideoView.collectAsState()
    val readerArticle by vm.readerArticle.collectAsState()
    val findState by vm.findState.collectAsState()
    val weather by vm.weather.collectAsState()
    val suggestions by vm.suggestions.collectAsState()
    val historySuggestions by vm.historySuggestions.collectAsState()
    val pendingDownload by vm.pendingDownload.collectAsState()
    val pendingCredential by vm.pendingCredential.collectAsState()
    val autofillCandidates by vm.autofillCandidates.collectAsState()
    val pendingPermission by vm.pendingPermission.collectAsState()
    val toastMessage by vm.toastMessage.collectAsState()

    val isBookmarked = remember(snap.bookmarks, focusedTab.url) {
        focusedTab.url.isNotBlank() && snap.bookmarks.any { it.url == focusedTab.url }
    }

    var showMenuSheet by remember { mutableStateOf(false) }
    var showTranslateDialog by remember { mutableStateOf(false) }
    var isEditingOmnibox by remember { mutableStateOf(false) }
    var omniboxValue by remember { mutableStateOf(TextFieldValue("")) }
    var startSearchFocusTrigger by remember { mutableIntStateOf(0) }
    val addressFocusRequester = remember { FocusRequester() }

    LaunchedEffect(focusedTab.id, focusedTab.isStartPage) {
        if (focusedTab.isStartPage) isEditingOmnibox = false
    }

    LaunchedEffect(isEditingOmnibox) {
        if (isEditingOmnibox) {
            delay(50)
            runCatching {
                addressFocusRequester.requestFocus()
                keyboard?.show()
            }
        }
    }

    LaunchedEffect(focusAddressTrigger) {
        if (focusAddressTrigger > 0) {
            if (focusedTab.isStartPage) {
                isEditingOmnibox = false
                startSearchFocusTrigger++
            } else {
                val url = focusedTab.url
                omniboxValue = TextFieldValue(url, TextRange(0, url.length))
                isEditingOmnibox = true
            }
        }
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2500)
            vm.clearToast()
        }
    }

    fun submitToolbarUrl(raw: String = omniboxValue.text) {
        val q = raw.trim()
        isEditingOmnibox = false
        keyboard?.hide()
        if (q.isNotEmpty()) vm.navigateTo(q)
    }

    BackHandler(enabled = true) {
        when {
            customVideoView != null -> customVideoView?.second?.onCustomViewHidden()
            sidebarOpen -> vm.setSidebarOpen(false)
            activePanel != ActivePanel.NONE -> vm.setActivePanel(ActivePanel.NONE)
            isEditingOmnibox -> {
                isEditingOmnibox = false
                vm.clearSuggestions()
            }
            findState.active -> vm.setFindActive(false)
            isFullscreen -> vm.toggleFullscreen()
            else -> vm.goBack()
        }
    }

    val hideChrome = isFullscreen || isInPipMode || focusedTab.isAppMode

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.backgroundBase)
            .let { if (isFullscreen || isInPipMode) it else it.statusBarsPadding().navigationBarsPadding() }
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Website App Mode minimal header bar
            if (focusedTab.isAppMode && !isFullscreen && !isInPipMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.surfaceSolid)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(onClick = { vm.goBack() }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                        }
                        Text(
                            text = focusedTab.title.ifBlank { VeyraNative.formatDisplayHost(focusedTab.url) },
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { vm.reloadOrStop() }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Reload", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { vm.toggleAppMode() }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Exit App Mode", tint = palette.accentPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Optional Top Address Bar
            if (!hideChrome && settings.addressBarPosition == AddressBarPosition.TOP) {
                BrowserToolbar(
                    activeTab = focusedTab,
                    tabsCount = snap.workspaceTabs.size,
                    isEditing = isEditingOmnibox && !focusedTab.isStartPage,
                    omniboxValue = omniboxValue,
                    settings = settings,
                    focusRequester = addressFocusRequester,
                    onOmniboxValueChange = {
                        omniboxValue = it
                        vm.updateOmniboxQuery(it.text)
                    },
                    onStartEdit = {
                        if (focusedTab.isStartPage) {
                            isEditingOmnibox = false
                            startSearchFocusTrigger++
                        } else {
                            val url = focusedTab.url
                            omniboxValue = TextFieldValue(url, TextRange(0, url.length))
                            isEditingOmnibox = true
                        }
                    },
                    onSubmitUrl = { submitToolbarUrl() },
                    onCancelEdit = {
                        isEditingOmnibox = false
                        vm.clearSuggestions()
                    },
                    onSidebar = { vm.toggleSidebar() },
                    onBack = { vm.goBack() },
                    onForward = { vm.goForward() },
                    onReloadOrStop = { vm.reloadOrStop() },
                    onHome = { vm.goHome() },
                    onReader = { vm.toggleReaderMode() },
                    onShield = { vm.setActivePanel(ActivePanel.SITE_SHIELD) },
                    onTabs = { vm.setActivePanel(ActivePanel.TAB_SWITCHER) },
                    onMenu = { showMenuSheet = true }
                )
            }

            // Split-Screen Control Header
            if (split.enabled && secondaryTab != null && !isInPipMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.surfaceSolid)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Split View · Pane ${split.focusedPane + 1} active",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accentPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            Icons.Rounded.SwapHoriz,
                            contentDescription = "Swap panes",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(20.dp).clickable { vm.swapSplitScreenPanes() }
                        )
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Close split",
                            tint = palette.danger,
                            modifier = Modifier.size(20.dp).clickable { vm.disableSplitScreen() }
                        )
                    }
                }
            }

            if (findState.active) {
                FindInPageBar(
                    query = findState.query,
                    activeMatch = findState.activeMatch,
                    totalMatches = findState.totalMatches,
                    onQueryChange = vm::updateFindQuery,
                    onPrev = { vm.findNext(false) },
                    onNext = { vm.findNext(true) },
                    onClose = { vm.setFindActive(false) }
                )
            }

            // Content Area: Single Pane OR Simultaneous Dual Split-Screen Panes
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (split.enabled && secondaryTab != null) {
                    if (isLandscape) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .weight(split.splitRatio.coerceIn(0.25f, 0.75f))
                                    .fillMaxHeight()
                                    .border(
                                        width = if (split.focusedPane == 0) 2.dp else 0.dp,
                                        color = if (split.focusedPane == 0) palette.accentPrimary else Color.Transparent
                                    )
                            ) {
                                TabViewportPane(
                                    tab = activeTab,
                                    snap = snap,
                                    vm = vm,
                                    weather = weather,
                                    suggestions = suggestions,
                                    historySuggestions = historySuggestions,
                                    startSearchFocusTrigger = startSearchFocusTrigger,
                                    onFocusPane = { vm.setFocusedSplitPane(0) },
                                    onSearchFocused = { isEditingOmnibox = false; vm.setFocusedSplitPane(0) }
                                )
                            }

                            // Draggable Vertical Divider
                            Box(
                                modifier = Modifier
                                    .width(8.dp)
                                    .fillMaxHeight()
                                    .background(palette.surfaceSolid)
                                    .pointerInput(Unit) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            vm.setSplitRatio(split.splitRatio + dragAmount.x / 1000f)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(modifier = Modifier.width(3.dp).height(36.dp).clip(CircleShape).background(palette.accentPrimary))
                            }

                            Box(
                                modifier = Modifier
                                    .weight((1f - split.splitRatio).coerceIn(0.25f, 0.75f))
                                    .fillMaxHeight()
                                    .border(
                                        width = if (split.focusedPane == 1) 2.dp else 0.dp,
                                        color = if (split.focusedPane == 1) palette.accentPrimary else Color.Transparent
                                    )
                            ) {
                                TabViewportPane(
                                    tab = secondaryTab,
                                    snap = snap,
                                    vm = vm,
                                    weather = weather,
                                    suggestions = suggestions,
                                    historySuggestions = historySuggestions,
                                    startSearchFocusTrigger = startSearchFocusTrigger,
                                    onFocusPane = { vm.setFocusedSplitPane(1) },
                                    onSearchFocused = { isEditingOmnibox = false; vm.setFocusedSplitPane(1) }
                                )
                            }
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .weight(split.splitRatio.coerceIn(0.25f, 0.75f))
                                    .fillMaxWidth()
                                    .border(
                                        width = if (split.focusedPane == 0) 2.dp else 0.dp,
                                        color = if (split.focusedPane == 0) palette.accentPrimary else Color.Transparent
                                    )
                            ) {
                                TabViewportPane(
                                    tab = activeTab,
                                    snap = snap,
                                    vm = vm,
                                    weather = weather,
                                    suggestions = suggestions,
                                    historySuggestions = historySuggestions,
                                    startSearchFocusTrigger = startSearchFocusTrigger,
                                    onFocusPane = { vm.setFocusedSplitPane(0) },
                                    onSearchFocused = { isEditingOmnibox = false; vm.setFocusedSplitPane(0) }
                                )
                            }

                            // Draggable Horizontal Divider
                            Box(
                                modifier = Modifier
                                    .height(10.dp)
                                    .fillMaxWidth()
                                    .background(palette.surfaceSolid)
                                    .pointerInput(Unit) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            vm.setSplitRatio(split.splitRatio + dragAmount.y / 1400f)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(modifier = Modifier.width(40.dp).height(3.dp).clip(CircleShape).background(palette.accentPrimary))
                            }

                            Box(
                                modifier = Modifier
                                    .weight((1f - split.splitRatio).coerceIn(0.25f, 0.75f))
                                    .fillMaxWidth()
                                    .border(
                                        width = if (split.focusedPane == 1) 2.dp else 0.dp,
                                        color = if (split.focusedPane == 1) palette.accentPrimary else Color.Transparent
                                    )
                            ) {
                                TabViewportPane(
                                    tab = secondaryTab,
                                    snap = snap,
                                    vm = vm,
                                    weather = weather,
                                    suggestions = suggestions,
                                    historySuggestions = historySuggestions,
                                    startSearchFocusTrigger = startSearchFocusTrigger,
                                    onFocusPane = { vm.setFocusedSplitPane(1) },
                                    onSearchFocused = { isEditingOmnibox = false; vm.setFocusedSplitPane(1) }
                                )
                            }
                        }
                    }
                } else {
                    TabViewportPane(
                        tab = activeTab,
                        snap = snap,
                        vm = vm,
                        weather = weather,
                        suggestions = suggestions,
                        historySuggestions = historySuggestions,
                        startSearchFocusTrigger = startSearchFocusTrigger,
                        onFocusPane = {},
                        onSearchFocused = { isEditingOmnibox = false }
                    )
                }

                // Reader Mode Overlay
                readerArticle?.let { article ->
                    if (focusedTab.isReaderModeActive) {
                        ReaderModeOverlay(article = article, onClose = { vm.toggleReaderMode() })
                    }
                }

                // Toolbar autocomplete dropdown when editing top/bottom omnibox
                if (!focusedTab.isStartPage && isEditingOmnibox &&
                    omniboxValue.text.isNotBlank() &&
                    (suggestions.isNotEmpty() || historySuggestions.isNotEmpty())
                ) {
                    Column(
                        modifier = Modifier
                            .align(
                                if (settings.addressBarPosition == AddressBarPosition.TOP) Alignment.TopCenter
                                else Alignment.BottomCenter
                            )
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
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
                                    .clickable { submitToolbarUrl(h.url) }
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.History, contentDescription = null, tint = palette.accentPrimary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(h.title, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        suggestions.take(4).forEachIndexed { idx, sug ->
                            if (idx > 0 || historySuggestions.isNotEmpty()) {
                                HorizontalDivider(color = palette.hairline, thickness = 0.5.dp)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { submitToolbarUrl(sug) }
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(sug, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                focusedTab.lastBlockedPopupUrl?.let {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(14.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.surfaceSolid.copy(alpha = 0.95f))
                            .border(1.dp, palette.accentPrimary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Pop-up blocked (${focusedTab.blockedPopupsCount})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Allow",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.accentPrimary,
                            modifier = Modifier.clickable { vm.allowBlockedPopupOnce() }
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Dismiss",
                            tint = palette.textMuted,
                            modifier = Modifier.size(18.dp).clickable {
                                vm.dismissPopupBanner(focusedTab.id)
                            }
                        )
                    }
                }

                if (autofillCandidates.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(14.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.surfaceSolid.copy(alpha = 0.96f))
                            .border(1.dp, palette.accentPrimary.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, tint = palette.accentPrimary, modifier = Modifier.size(18.dp))
                        autofillCandidates.take(2).forEach { cred ->
                            Text(
                                text = "Fill ${cred.username}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.onAccent,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(palette.accentPrimary)
                                    .clickable { vm.applyAutofillCredential(cred) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        if (snap.autofillProfile.email.isNotBlank()) {
                            Text(
                                text = "Profile",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accentPrimary,
                                modifier = Modifier.clickable { vm.applyAutofillProfile() }
                            )
                        }
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = palette.textMuted,
                            modifier = Modifier.size(18.dp).clickable { vm.dismissAutofillBar() }
                        )
                    }
                }
            }

            // Bottom Liquid Glass Capsule Toolbar
            if (!hideChrome && settings.addressBarPosition == AddressBarPosition.BOTTOM) {
                BrowserToolbar(
                    activeTab = focusedTab,
                    tabsCount = snap.workspaceTabs.size,
                    isEditing = isEditingOmnibox && !focusedTab.isStartPage,
                    omniboxValue = omniboxValue,
                    settings = settings,
                    focusRequester = addressFocusRequester,
                    onOmniboxValueChange = {
                        omniboxValue = it
                        vm.updateOmniboxQuery(it.text)
                    },
                    onStartEdit = {
                        if (focusedTab.isStartPage) {
                            isEditingOmnibox = false
                            startSearchFocusTrigger++
                        } else {
                            val url = focusedTab.url
                            omniboxValue = TextFieldValue(url, TextRange(0, url.length))
                            isEditingOmnibox = true
                        }
                    },
                    onSubmitUrl = { submitToolbarUrl() },
                    onCancelEdit = {
                        isEditingOmnibox = false
                        vm.clearSuggestions()
                    },
                    onSidebar = { vm.toggleSidebar() },
                    onBack = { vm.goBack() },
                    onForward = { vm.goForward() },
                    onReloadOrStop = { vm.reloadOrStop() },
                    onHome = { vm.goHome() },
                    onReader = { vm.toggleReaderMode() },
                    onShield = { vm.setActivePanel(ActivePanel.SITE_SHIELD) },
                    onTabs = { vm.setActivePanel(ActivePanel.TAB_SWITCHER) },
                    onMenu = { showMenuSheet = true }
                )
            }
        }

        if (isFullscreen && !isInPipMode) {
            AdaptivePrimaryButton(
                label = "Exit",
                icon = Icons.Rounded.FullscreenExit,
                onClick = { vm.toggleFullscreen() },
                modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
            )
        }

        customVideoView?.let { (videoView, _) ->
            Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                AndroidView(factory = { videoView }, modifier = Modifier.fillMaxSize())
                if (!isInPipMode) {
                    AdaptivePrimaryButton(
                        label = "PiP",
                        icon = Icons.Rounded.PictureInPictureAlt,
                        onClick = { vm.triggerPip() },
                        modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
                    )
                }
            }
        }

        // Slide-Out Vertical Tab Sidebar
        AnimatedVisibility(
            visible = sidebarOpen,
            enter = slideInHorizontally(initialOffsetX = { -it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { -it }) + fadeOut()
        ) {
            VerticalTabSidebar(
                workspaces = snap.workspaces,
                activeWorkspaceId = snap.activeWorkspaceId,
                tabGroups = snap.tabGroups,
                tabs = tabs,
                activeTabId = focusedTab.id,
                onSwitchWorkspace = vm::switchWorkspace,
                onCreateWorkspace = vm::createWorkspace,
                onSelectTab = { id ->
                    vm.switchToTab(id)
                    vm.setSidebarOpen(false)
                },
                onCloseTab = vm::closeTab,
                onNewTab = { gid ->
                    vm.createNewTab(groupId = gid)
                    vm.setSidebarOpen(false)
                },
                onReorderTab = vm::reorderTab,
                onTogglePinTab = vm::togglePinTab,
                onSleepTab = vm::sleepTab,
                onOpenInSplit = { id -> vm.enableSplitScreen(secondaryTabId = id) },
                onAssignTabToGroup = vm::assignTabToGroup,
                onCreateGroup = vm::createTabGroup,
                onToggleGroupCollapsed = vm::toggleTabGroupCollapsed,
                onSetGroupColor = vm::setTabGroupColor,
                onDeleteGroup = vm::deleteTabGroup,
                onOpenTabGrid = {
                    vm.setSidebarOpen(false)
                    vm.setActivePanel(ActivePanel.TAB_SWITCHER)
                },
                onDismiss = { vm.setSidebarOpen(false) }
            )
        }

        AnimatedVisibility(
            visible = activePanel != ActivePanel.NONE,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            when (activePanel) {
                ActivePanel.TAB_SWITCHER -> TabSwitcherOverlay(
                    tabs = snap.workspaceTabs,
                    activeTabId = focusedTab.id,
                    thumbnails = thumbnails,
                    closedTabs = snap.closedTabs,
                    layoutStyle = settings.tabLayoutStyle,
                    confirmCloseAll = settings.confirmCloseAllTabs,
                    onSelectTab = vm::switchToTab,
                    onDuplicateTab = vm::duplicateTab,
                    onCloseTab = vm::closeTab,
                    onNewTab = { priv -> vm.createNewTab(isPrivate = priv) },
                    onCloseAll = vm::closeAllTabs,
                    onRestoreClosedTab = { rec -> vm.restoreClosedTab(rec.id) },
                    onClearClosedTabs = vm::clearClosedTabs,
                    onDismiss = { vm.setActivePanel(ActivePanel.NONE) }
                )

                ActivePanel.BOOKMARKS -> BookmarksScreen(
                    bookmarks = snap.bookmarks,
                    onOpenUrl = { url -> vm.setActivePanel(ActivePanel.NONE); vm.navigateTo(url) },
                    onAddBookmark = vm::addBookmark,
                    onDeleteBookmark = { bm -> vm.deleteBookmark(bm.id) },
                    onExportHtml = vm::exportBookmarksHtml,
                    onImportHtml = vm::importBookmarksHtml,
                    onToast = vm::showToast,
                    onClose = { vm.setActivePanel(ActivePanel.NONE) }
                )

                ActivePanel.HISTORY -> HistoryScreen(
                    history = snap.history,
                    onOpenUrl = { url -> vm.setActivePanel(ActivePanel.NONE); vm.navigateTo(url) },
                    onDeleteItem = { item -> vm.deleteHistoryItem(item.id) },
                    onClearHistory = vm::clearHistorySince,
                    onClose = { vm.setActivePanel(ActivePanel.NONE) }
                )

                ActivePanel.DOWNLOADS -> DownloadsScreen(
                    downloads = snap.downloads,
                    onStartManualDownload = vm::startManualDownload,
                    onPauseDownload = vm.downloadManager::pauseDownload,
                    onResumeDownload = vm.downloadManager::resumeDownload,
                    onOpenFile = { dl ->
                        if (!vm.downloadManager.openDownloadedFile(dl)) vm.showToast("Unable to open file")
                    },
                    onCancelDownload = vm.downloadManager::cancelDownload,
                    onDeleteDownload = vm::deleteDownload,
                    onClearAll = vm::clearDownloads,
                    onClose = { vm.setActivePanel(ActivePanel.NONE) }
                )

                ActivePanel.PASSWORDS -> PasswordManagerScreen(
                    credentials = snap.credentials,
                    autofillProfile = snap.autofillProfile,
                    onSaveCredential = vm::saveCredential,
                    onDeleteCredential = vm::deleteCredential,
                    onSaveAutofillProfile = vm::saveAutofillProfile,
                    onToast = vm::showToast,
                    onClose = { vm.setActivePanel(ActivePanel.NONE) }
                )

                ActivePanel.BACKGROUND_CUSTOMIZER -> BackgroundCustomizerScreen(
                    config = settings.background,
                    onUpdateConfig = vm::updateBackgroundConfig,
                    onUploadMedia = vm::saveCustomBackgroundMedia,
                    onResetDefault = {
                        vm.updateBackgroundConfig { BackgroundConfig() }
                        vm.showToast("Background reset to default")
                    },
                    onClose = { vm.setActivePanel(ActivePanel.NONE) }
                )

                ActivePanel.THEME_STUDIO -> ThemeStudioScreen(
                    settings = settings,
                    presets = snap.customThemes,
                    onUpdateSettings = vm::updateSettings,
                    onApplyPreset = vm::applyThemePreset,
                    onSavePreset = vm::saveCustomThemePreset,
                    onDeletePreset = vm::deleteCustomThemePreset,
                    onClose = { vm.setActivePanel(ActivePanel.NONE) }
                )

                ActivePanel.EXTENSIONS -> ExtensionsScreen(
                    extensions = snap.extensions,
                    onInstall = vm::installExtension,
                    onToggle = vm::toggleExtension,
                    onUninstall = vm::uninstallExtension,
                    onAddCustom = vm::addCustomExtension,
                    onClose = { vm.setActivePanel(ActivePanel.NONE) }
                )

                ActivePanel.READING_LIST -> ReadingListScreen(
                    items = snap.readingList,
                    onAddActivePage = vm::addActiveToReadingList,
                    onOpenUrl = { url -> vm.setActivePanel(ActivePanel.NONE); vm.navigateTo(url) },
                    onToggleRead = vm::toggleReadingListRead,
                    onDelete = vm::deleteReadingListItem,
                    onClose = { vm.setActivePanel(ActivePanel.NONE) }
                )

                ActivePanel.QUICK_NOTES -> QuickNotesScreen(
                    notes = snap.quickNotes,
                    activePageUrl = focusedTab.url,
                    onUpsertNote = vm::upsertQuickNote,
                    onDeleteNote = vm::deleteQuickNote,
                    onOpenUrl = { url -> vm.setActivePanel(ActivePanel.NONE); vm.navigateTo(url) },
                    onClose = { vm.setActivePanel(ActivePanel.NONE) }
                )

                ActivePanel.QR_GENERATOR -> QrGeneratorScreen(
                    initialUrl = focusedTab.url,
                    onGenerateQr = vm::generateQr,
                    onToast = vm::showToast,
                    onClose = { vm.setActivePanel(ActivePanel.NONE) }
                )

                ActivePanel.SETTINGS -> SettingsScreen(
                    settings = settings,
                    sitePermissions = snap.sitePermissions,
                    hasLastSession = snap.lastSessionUrls.isNotEmpty(),
                    onUpdateSettings = vm::updateSettings,
                    onAddCustomSearchEngine = vm::addCustomSearchEngine,
                    onDeleteCustomSearchEngine = vm::deleteCustomSearchEngine,
                    onOpenPanel = vm::setActivePanel,
                    onDeleteSitePermission = { perm -> vm.deleteSitePermission(perm.origin) },
                    onClearData = vm::clearAllBrowsingData,
                    onRestoreSession = vm::restoreLastSession,
                    onExportBackupJson = vm::exportFullBackupJson,
                    onImportBackupJson = vm::importFullBackupJson,
                    onToast = vm::showToast,
                    onResetSettings = vm::resetSettings,
                    onClose = { vm.setActivePanel(ActivePanel.NONE) }
                )

                ActivePanel.DEV_TOOLS -> DevToolsSheet(
                    activeUrl = focusedTab.url,
                    webView = vm.webViewPool.findWebView(focusedTab.id),
                    consoleLogs = snap.consoleLogs,
                    networkLogs = snap.networkLogs,
                    onEvaluateJs = vm::evaluateDevToolsJs,
                    onClearConsole = vm::clearConsoleLogs,
                    onClearNetwork = vm::clearNetworkLogs,
                    onClose = { vm.setActivePanel(ActivePanel.NONE) }
                )

                ActivePanel.SITE_SHIELD -> {
                    val host = VeyraNative.extractHost(focusedTab.url).ifBlank { "current-site" }
                    val existing = snap.sitePermissions.firstOrNull { it.origin == host } ?: SitePermission(origin = host)
                    SiteShieldSheet(
                        url = focusedTab.url,
                        blockedCountOnTab = focusedTab.blockedAdsCount,
                        permission = existing,
                        onUpdatePermission = { perm -> vm.upsertSitePermission(perm); vm.reloadOrStop() },
                        onResetSite = { vm.deleteSitePermission(existing.origin); vm.reloadOrStop(); vm.setActivePanel(ActivePanel.NONE) },
                        onClose = { vm.setActivePanel(ActivePanel.NONE) }
                    )
                }

                ActivePanel.NONE -> Unit
            }
        }

        toastMessage?.let { msg ->
            Snackbar(modifier = Modifier.align(Alignment.TopCenter).padding(top = 16.dp, start = 16.dp, end = 16.dp)) {
                Text(msg)
            }
        }
    }

    if (showMenuSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMenuSheet = false },
            containerColor = palette.surfaceSolid,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
        ) {
            BrowserActionMenu(
                activeTab = focusedTab,
                splitEnabled = split.enabled,
                isBookmarked = isBookmarked,
                onNewTab = { showMenuSheet = false; vm.createNewTab(isPrivate = false) },
                onNewPrivateTab = { showMenuSheet = false; vm.createNewTab(isPrivate = true) },
                onDuplicateTab = { showMenuSheet = false; vm.duplicateTab(focusedTab.id) },
                onToggleBookmark = { showMenuSheet = false; vm.toggleBookmarkActive() },
                onSaveReadingList = { showMenuSheet = false; vm.addActiveToReadingList() },
                onToggleSplitScreen = {
                    showMenuSheet = false
                    if (split.enabled) vm.disableSplitScreen() else vm.enableSplitScreen()
                },
                onToggleAppMode = { showMenuSheet = false; vm.toggleAppMode() },
                onInstallWebApp = { showMenuSheet = false; vm.installWebsiteAsAppShortcut() },
                onEnterPip = { showMenuSheet = false; vm.triggerPip() },
                onFindInPage = { showMenuSheet = false; vm.setFindActive(true) },
                onReaderMode = { showMenuSheet = false; vm.toggleReaderMode() },
                onTranslate = { showMenuSheet = false; showTranslateDialog = true },
                onZoomIn = { vm.adjustZoom(10) },
                onZoomOut = { vm.adjustZoom(-10) },
                onZoomReset = { vm.adjustZoom(0, reset = true) },
                onToggleDesktop = { showMenuSheet = false; vm.toggleDesktopMode() },
                onShare = {
                    showMenuSheet = false
                    if (focusedTab.url.isNotBlank()) {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, focusedTab.title)
                            putExtra(Intent.EXTRA_TEXT, focusedTab.url)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share via"))
                    }
                },
                onFullscreen = { showMenuSheet = false; vm.toggleFullscreen() },
                onOpenPanel = { panel -> showMenuSheet = false; vm.setActivePanel(panel) }
            )
        }
    }

    if (showTranslateDialog) {
        AlertDialog(
            onDismissRequest = { showTranslateDialog = false },
            title = { Text("Translate Page") },
            text = {
                LazyColumn(modifier = Modifier.height(300.dp)) {
                    if (focusedTab.isTranslated) {
                        item {
                            TextButton(onClick = { showTranslateDialog = false; vm.restoreOriginalLanguage() }) {
                                Text("Restore Original Language", color = palette.accentPrimary)
                            }
                        }
                    }
                    items(PageTranslator.SUPPORTED_LANGUAGES.size) { idx ->
                        val lang = PageTranslator.SUPPORTED_LANGUAGES[idx]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showTranslateDialog = false; vm.translateCurrentPage(lang.code) }
                                .padding(vertical = 10.dp, horizontal = 8.dp)
                        ) {
                            Text("${lang.name} (${lang.code})", color = palette.textPrimary)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showTranslateDialog = false }) { Text("Cancel") } }
        )
    }

    pendingDownload?.let { dl ->
        AlertDialog(
            onDismissRequest = { vm.confirmPendingDownload(false) },
            title = { Text("Potentially Unsafe File") },
            text = { Text("\"${dl.fileName}\" is an executable or package file. Only download files from sources you trust.") },
            confirmButton = {
                TextButton(onClick = { vm.confirmPendingDownload(true) }) { Text("Download Anyway", color = palette.warning) }
            },
            dismissButton = { TextButton(onClick = { vm.confirmPendingDownload(false) }) { Text("Cancel") } }
        )
    }

    pendingCredential?.let { cred ->
        AlertDialog(
            onDismissRequest = { vm.confirmSaveCredential(false) },
            title = { Text("Save Password?") },
            text = { Text("Save login for ${cred.username} on ${cred.origin} in VEYRA's Rust AES-256-GCM vault?") },
            confirmButton = { TextButton(onClick = { vm.confirmSaveCredential(true) }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { vm.confirmSaveCredential(false) }) { Text("Not Now") } }
        )
    }

    pendingPermission?.let { perm ->
        AlertDialog(
            onDismissRequest = { vm.resolvePermissionPrompt(allow = false, remember = false) },
            title = { Text("Site Permission Request") },
            text = { Text("${VeyraNative.extractHost(perm.origin)} wants access to your ${perm.permissionType}.") },
            confirmButton = { TextButton(onClick = { vm.resolvePermissionPrompt(allow = true, remember = true) }) { Text("Allow") } },
            dismissButton = { TextButton(onClick = { vm.resolvePermissionPrompt(allow = false, remember = true) }) { Text("Block") } }
        )
    }
}

@Composable
private fun TabViewportPane(
    tab: BrowserTab,
    snap: com.veyra.browser.rust.BrowserSnapshot,
    vm: BrowserViewModel,
    weather: com.veyra.browser.rust.WeatherData?,
    suggestions: List<String>,
    historySuggestions: List<com.veyra.browser.rust.HistoryItem>,
    startSearchFocusTrigger: Int,
    onFocusPane: () -> Unit,
    onSearchFocused: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(enabled = snap.splitScreen.enabled) { onFocusPane() }
    ) {
        if (tab.isStartPage) {
            StartPageScreen(
                settings = snap.settings,
                isPrivate = tab.isPrivate,
                shortcuts = snap.shortcuts,
                frequentlyVisited = snap.frequentlyVisited,
                recentlyVisited = snap.recentlyVisited,
                bookmarks = snap.bookmarks,
                readingListCount = snap.readingList.count { !it.isRead },
                notesCount = snap.quickNotes.size,
                hasLastSession = snap.lastSessionUrls.isNotEmpty(),
                weather = weather,
                totalBlocked = snap.totalAdsBlocked to snap.totalTrackersBlocked,
                suggestions = suggestions,
                historySuggestions = historySuggestions,
                focusSearchTrigger = startSearchFocusTrigger,
                onSearchFocused = onSearchFocused,
                onQueryChanged = vm::updateOmniboxQuery,
                onNavigate = { vm.navigateTo(it, tab.id) },
                onSelectSearchEngine = { eng -> vm.updateSettings { it.copy(selectedSearchEngineId = eng.id) } },
                onRefreshWeather = { city -> vm.updateWeatherCity(city) },
                onAddShortcut = { title, url, color -> vm.addShortcut(title, url, color) },
                onDeleteShortcut = { sc -> vm.deleteShortcut(sc.id) },
                onOpenPanel = { vm.setActivePanel(it) },
                onOpenPrivateTab = { vm.createNewTab(isPrivate = true) },
                onRestoreLastSession = { vm.restoreLastSession() }
            )
        } else {
            AndroidView(
                factory = { ctx ->
                    SwipeRefreshLayout(ctx).apply {
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setOnRefreshListener {
                            vm.reloadOrStop(tab.id)
                            isRefreshing = false
                        }
                    }
                },
                update = { swipeLayout ->
                    val wv = vm.webViewPool.getWebView(tab)
                    wv.setOnTouchListener { _, _ ->
                        if (snap.splitScreen.enabled) onFocusPane()
                        false
                    }
                    swipeLayout.setOnChildScrollUpCallback { _, _ -> wv.canScrollVertically(-1) }
                    val currentChild = if (swipeLayout.childCount > 1) swipeLayout.getChildAt(1) else null
                    if (currentChild !== wv) {
                        val toRemove = mutableListOf<android.view.View>()
                        for (i in 0 until swipeLayout.childCount) {
                            val c = swipeLayout.getChildAt(i)
                            if (c is android.webkit.WebView) toRemove.add(c)
                        }
                        toRemove.forEach { swipeLayout.removeView(it) }
                        (wv.parent as? ViewGroup)?.removeView(wv)
                        swipeLayout.addView(
                            wv,
                            ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                    }
                    swipeLayout.isRefreshing = false
                },
                modifier = Modifier.fillMaxSize()
            )

            tab.safeBrowsingThreatUrl?.let { badUrl ->
                SafeBrowsingInterstitial(
                    threatUrl = badUrl,
                    onBackToSafety = { vm.goBack(tab.id) },
                    onProceedAnyway = { vm.proceedPastSafeBrowsingWarning(tab.id) }
                )
            }
        }
    }
}

@Composable
private fun BrowserToolbar(
    activeTab: BrowserTab,
    tabsCount: Int,
    isEditing: Boolean,
    omniboxValue: TextFieldValue,
    settings: com.veyra.browser.rust.BrowserSettings,
    focusRequester: FocusRequester,
    onOmniboxValueChange: (TextFieldValue) -> Unit,
    onStartEdit: () -> Unit,
    onSubmitUrl: () -> Unit,
    onCancelEdit: () -> Unit,
    onSidebar: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReloadOrStop: () -> Unit,
    onHome: () -> Unit,
    onReader: () -> Unit,
    onShield: () -> Unit,
    onTabs: () -> Unit,
    onMenu: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    val compact = settings.compactToolbar
    val isSecure = activeTab.url.startsWith("https://", ignoreCase = true)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = if (compact) 4.dp else 8.dp)
    ) {
        LiquidGlassBox(
            modifier = Modifier.fillMaxWidth(),
            role = LiquidGlassRole.DOCK,
            cornerRadius = settings.customCornerRadiusDp.dp,
            elevated = true,
            accentGlow = activeTab.isPrivate
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = if (compact) 4.dp else 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isEditing) {
                        if (settings.showSidebarButton) {
                            IconButton(onClick = onSidebar, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.ViewSidebar, contentDescription = "Vertical Tabs", tint = palette.accentPrimary, modifier = Modifier.size(19.dp))
                            }
                        }
                        IconButton(onClick = onBack, enabled = !activeTab.isStartPage, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = if (!activeTab.isStartPage) palette.textPrimary else palette.textMuted, modifier = Modifier.size(19.dp))
                        }
                        if (!compact && settings.showForwardButton) {
                            IconButton(onClick = onForward, enabled = activeTab.canGoForward, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.ArrowForward, contentDescription = "Forward", tint = if (activeTab.canGoForward) palette.textPrimary else palette.textMuted, modifier = Modifier.size(19.dp))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black.copy(alpha = 0.36f))
                            .border(1.dp, palette.hairline, RoundedCornerShape(16.dp))
                            .clickable(enabled = !isEditing) { onStartEdit() }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!activeTab.isStartPage && !isEditing) {
                            Icon(
                                imageVector = if (isSecure) Icons.Rounded.Lock else Icons.Rounded.Shield,
                                contentDescription = "Site Shield",
                                tint = if (isSecure) palette.success else palette.accentPrimary,
                                modifier = Modifier.size(16.dp).clickable { onShield() }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }

                        if (isEditing) {
                            Box(modifier = Modifier.weight(1f)) {
                                if (omniboxValue.text.isEmpty()) {
                                    Text("Search or enter URL…", style = MaterialTheme.typography.bodyMedium, color = palette.textMuted)
                                }
                                BasicTextField(
                                    value = omniboxValue,
                                    onValueChange = onOmniboxValueChange,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                                    cursorBrush = SolidColor(palette.accentPrimary),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(onSearch = { onSubmitUrl() }, onGo = { onSubmitUrl() }, onDone = { onSubmitUrl() }, onSend = { onSubmitUrl() }),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(focusRequester)
                                        .onPreviewKeyEvent { event ->
                                            if ((event.key == Key.Enter || event.key == Key.NumPadEnter) && event.type == KeyEventType.KeyUp) {
                                                onSubmitUrl(); true
                                            } else false
                                        }
                                )
                            }
                            if (omniboxValue.text.isNotEmpty()) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = palette.textMuted, modifier = Modifier.padding(horizontal = 4.dp).size(17.dp).clickable { onOmniboxValueChange(TextFieldValue("")) })
                            } else {
                                Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = palette.textMuted, modifier = Modifier.padding(horizontal = 4.dp).size(17.dp).clickable { onCancelEdit() })
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.accentPrimary)
                                    .clickable { onSubmitUrl() }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("Go", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = palette.onAccent)
                            }
                        } else {
                            if (activeTab.isStartPage) {
                                Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.accentPrimary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = if (activeTab.isStartPage) "Search the web…" else VeyraNative.formatDisplayHost(activeTab.url),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (activeTab.isStartPage) palette.textSecondary else palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (activeTab.isReaderModeAvailable) {
                                Icon(Icons.Rounded.AutoStories, contentDescription = "Reader Mode", tint = if (activeTab.isReaderModeActive) palette.accentPrimary else palette.textSecondary, modifier = Modifier.padding(start = 6.dp).size(17.dp).clickable { onReader() })
                            }
                            if (!activeTab.isStartPage) {
                                Icon(
                                    imageVector = if (activeTab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                    contentDescription = "Reload",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.padding(start = 6.dp).size(17.dp).clickable { onReloadOrStop() }
                                )
                            }
                        }
                    }

                    if (!isEditing) {
                        if (settings.showHomeButton) {
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(onClick = onHome, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.Home, contentDescription = "Home", tint = palette.textPrimary, modifier = Modifier.size(19.dp))
                            }
                        }
                        Spacer(modifier = Modifier.width(2.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.accentPrimary)
                                .clickable { onTabs() }
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = "$tabsCount", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = palette.onAccent)
                        }
                        IconButton(onClick = onMenu, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Menu", tint = palette.textPrimary, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                LiquidLoadingBar(progress = activeTab.progress, visible = activeTab.isLoading)
            }
        }
    }
}

@Composable
private fun BrowserActionMenu(
    activeTab: BrowserTab,
    splitEnabled: Boolean,
    isBookmarked: Boolean,
    onNewTab: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onDuplicateTab: () -> Unit,
    onToggleBookmark: () -> Unit,
    onSaveReadingList: () -> Unit,
    onToggleSplitScreen: () -> Unit,
    onToggleAppMode: () -> Unit,
    onInstallWebApp: () -> Unit,
    onEnterPip: () -> Unit,
    onFindInPage: () -> Unit,
    onReaderMode: () -> Unit,
    onTranslate: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onZoomReset: () -> Unit,
    onToggleDesktop: () -> Unit,
    onShare: () -> Unit,
    onFullscreen: () -> Unit,
    onOpenPanel: (ActivePanel) -> Unit
) {
    val palette = LocalVeyraPalette.current

    data class MenuAction(
        val icon: ImageVector,
        val label: String,
        val highlighted: Boolean = false,
        val onClick: () -> Unit
    )

    val actions = listOf(
        MenuAction(Icons.Rounded.Add, "New Tab", onClick = onNewTab),
        MenuAction(Icons.Rounded.VisibilityOff, "Private Tab", activeTab.isPrivate, onNewPrivateTab),
        MenuAction(Icons.Rounded.Splitscreen, if (splitEnabled) "Exit Split" else "Split View", splitEnabled, onToggleSplitScreen),
        MenuAction(Icons.Rounded.DesktopWindows, "Desktop Site", activeTab.isDesktopMode, onToggleDesktop),
        MenuAction(if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, if (isBookmarked) "Bookmarked" else "Bookmark", isBookmarked, onToggleBookmark),
        MenuAction(Icons.Rounded.Bookmarks, "Save Read", onClick = onSaveReadingList),
        MenuAction(Icons.Rounded.AutoStories, "Reader", activeTab.isReaderModeActive, onReaderMode),
        MenuAction(Icons.Rounded.Translate, "Translate", activeTab.isTranslated, onTranslate),
        MenuAction(Icons.Rounded.Apps, "App Mode", activeTab.isAppMode, onToggleAppMode),
        MenuAction(Icons.Rounded.AddToHomeScreen, "Install App", onClick = onInstallWebApp),
        MenuAction(Icons.Rounded.PictureInPictureAlt, "PiP Window", onClick = onEnterPip),
        MenuAction(Icons.Rounded.QrCode2, "QR Code", onClick = { onOpenPanel(ActivePanel.QR_GENERATOR) }),
        MenuAction(Icons.Rounded.Extension, "Extensions", onClick = { onOpenPanel(ActivePanel.EXTENSIONS) }),
        MenuAction(Icons.Rounded.Palette, "Theme Studio", onClick = { onOpenPanel(ActivePanel.THEME_STUDIO) }),
        MenuAction(Icons.Rounded.Wallpaper, "Backgrounds", onClick = { onOpenPanel(ActivePanel.BACKGROUND_CUSTOMIZER) }),
        MenuAction(Icons.Rounded.EditNote, "Quick Notes", onClick = { onOpenPanel(ActivePanel.QUICK_NOTES) }),
        MenuAction(Icons.Rounded.Bookmark, "Bookmarks", onClick = { onOpenPanel(ActivePanel.BOOKMARKS) }),
        MenuAction(Icons.Rounded.History, "History", onClick = { onOpenPanel(ActivePanel.HISTORY) }),
        MenuAction(Icons.Rounded.Download, "Downloads", onClick = { onOpenPanel(ActivePanel.DOWNLOADS) }),
        MenuAction(Icons.Rounded.Key, "Passwords", onClick = { onOpenPanel(ActivePanel.PASSWORDS) }),
        MenuAction(Icons.Rounded.Search, "Find in Page", onClick = onFindInPage),
        MenuAction(Icons.Rounded.ContentCopy, "Duplicate", onClick = onDuplicateTab),
        MenuAction(Icons.Rounded.Fullscreen, "Fullscreen", onClick = onFullscreen),
        MenuAction(Icons.Rounded.Share, "Share", onClick = onShare),
        MenuAction(Icons.Rounded.Code, "DevTools", onClick = { onOpenPanel(ActivePanel.DEV_TOOLS) }),
        MenuAction(Icons.Rounded.Settings, "Settings", onClick = { onOpenPanel(ActivePanel.SETTINGS) })
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black.copy(alpha = 0.28f))
                .border(1.dp, palette.hairline, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Page Zoom", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onZoomOut) { Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out", tint = palette.textPrimary) }
                Text("${activeTab.zoomPercent}%", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = palette.accentPrimary, modifier = Modifier.clickable { onZoomReset() }.padding(horizontal = 6.dp))
                IconButton(onClick = onZoomIn) { Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in", tint = palette.textPrimary) }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            contentPadding = PaddingValues(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.height(360.dp)
        ) {
            items(actions) { item ->
                val bg = if (item.highlighted) palette.accentPrimary else Color.Black.copy(alpha = 0.26f)
                val fg = if (item.highlighted) palette.onAccent else palette.textPrimary
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(bg)
                        .border(1.dp, if (item.highlighted) Color.White.copy(alpha = 0.35f) else palette.hairline, RoundedCornerShape(14.dp))
                        .clickable { item.onClick() }
                        .padding(vertical = 11.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(imageVector = item.icon, contentDescription = item.label, tint = fg, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (item.highlighted) FontWeight.Bold else FontWeight.Medium),
                        color = fg,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun FindInPageBar(
    query: String,
    activeMatch: Int,
    totalMatches: Int,
    onQueryChange: (String) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surfaceSolid)
            .border(1.dp, palette.hairline, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) Text("Find in page…", color = palette.textMuted, style = MaterialTheme.typography.bodyMedium)
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                cursorBrush = SolidColor(palette.accentPrimary),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Text("$activeMatch/$totalMatches", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
        IconButton(onClick = onPrev, modifier = Modifier.size(32.dp)) { Icon(Icons.Rounded.ArrowUpward, contentDescription = "Previous", tint = palette.textPrimary, modifier = Modifier.size(18.dp)) }
        IconButton(onClick = onNext, modifier = Modifier.size(32.dp)) { Icon(Icons.Rounded.ArrowDownward, contentDescription = "Next", tint = palette.textPrimary, modifier = Modifier.size(18.dp)) }
        IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) { Icon(Icons.Rounded.Close, contentDescription = "Close find", tint = palette.textPrimary, modifier = Modifier.size(18.dp)) }
    }
}

@Composable
private fun SafeBrowsingInterstitial(
    threatUrl: String,
    onBackToSafety: () -> Unit,
    onProceedAnyway: () -> Unit
) {
    val palette = LocalVeyraPalette.current
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xFF1A0710)).padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(palette.surfaceSolid)
                .border(1.dp, palette.danger.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Rounded.Warning, contentDescription = null, tint = palette.danger, modifier = Modifier.size(44.dp))
            Text("Deceptive or Dangerous Site Ahead", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary, textAlign = TextAlign.Center)
            Text("VEYRA Safe Browsing blocked navigation to:\n$threatUrl", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary, textAlign = TextAlign.Center)
            AdaptivePrimaryButton(label = "Back to Safety", onClick = onBackToSafety, modifier = Modifier.fillMaxWidth())
            TextButton(onClick = onProceedAnyway) { Text("Proceed Anyway (Unsafe)", color = palette.danger) }
        }
    }
}
