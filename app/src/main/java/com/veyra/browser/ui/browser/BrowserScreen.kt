package com.veyra.browser.ui.browser

import android.content.Intent
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Translate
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
import com.veyra.browser.data.local.SitePermissionEntity
import com.veyra.browser.data.model.AddressBarPosition
import com.veyra.browser.engine.PageTranslator
import com.veyra.browser.engine.UrlAndSearchUtils
import com.veyra.browser.ui.ActivePanel
import com.veyra.browser.ui.BrowserViewModel
import com.veyra.browser.ui.panels.BackgroundCustomizerScreen
import com.veyra.browser.ui.panels.BookmarksScreen
import com.veyra.browser.ui.panels.DevToolsSheet
import com.veyra.browser.ui.panels.DownloadsScreen
import com.veyra.browser.ui.panels.HistoryScreen
import com.veyra.browser.ui.panels.PasswordManagerScreen
import com.veyra.browser.ui.panels.SettingsScreen
import com.veyra.browser.ui.panels.SiteShieldSheet
import com.veyra.browser.ui.startpage.StartPageScreen
import com.veyra.browser.ui.theme.AdaptivePrimaryButton
import com.veyra.browser.ui.theme.LiquidGlassBox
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

    val settings by vm.settings.collectAsState()
    val tabs by vm.tabs.collectAsState()
    val activeTabId by vm.activeTabId.collectAsState()
    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
    val thumbnails by vm.thumbnails.collectAsState()
    val activePanel by vm.activePanel.collectAsState()
    val isFullscreen by vm.isFullscreen.collectAsState()
    val customVideoView by vm.customVideoView.collectAsState()
    val readerArticle by vm.readerArticle.collectAsState()
    val findState by vm.findState.collectAsState()
    val weather by vm.weather.collectAsState()
    val totalBlocked by vm.totalBlocked.collectAsState()
    val closedTabs by vm.closedTabs.collectAsState()
    val bookmarks by vm.bookmarks.collectAsState()
    val history by vm.history.collectAsState()
    val frequentlyVisited by vm.frequentlyVisited.collectAsState()
    val recentlyVisited by vm.recentlyVisited.collectAsState()
    val downloads by vm.downloads.collectAsState()
    val sitePermissions by vm.sitePermissions.collectAsState()
    val shortcuts by vm.shortcuts.collectAsState()
    val credentials by vm.savedCredentials.collectAsState()
    val autofillProfile by vm.autofillProfile.collectAsState()
    val suggestions by vm.suggestions.collectAsState()
    val historySuggestions by vm.historySuggestions.collectAsState()
    val consoleLogs by vm.devTools.consoleLogs.collectAsState()
    val networkLogs by vm.devTools.networkLogs.collectAsState()

    val pendingDownload by vm.pendingDownload.collectAsState()
    val pendingCredential by vm.pendingCredential.collectAsState()
    val autofillCandidates by vm.autofillCandidates.collectAsState()
    val pendingPermission by vm.pendingPermission.collectAsState()
    val toastMessage by vm.toastMessage.collectAsState()

    val isBookmarked by vm.repo.observeIsBookmarked(activeTab.url).collectAsState(initial = false)

    var showMenuSheet by remember { mutableStateOf(false) }
    var showTranslateDialog by remember { mutableStateOf(false) }
    var isEditingOmnibox by remember { mutableStateOf(false) }
    var omniboxValue by remember { mutableStateOf(TextFieldValue("")) }
    var startSearchFocusTrigger by remember { mutableIntStateOf(0) }
    val addressFocusRequester = remember { FocusRequester() }

    // Never allow toolbar omnibox edit state to linger when returning to Start Page
    LaunchedEffect(activeTab.id, activeTab.isStartPage) {
        if (activeTab.isStartPage) {
            isEditingOmnibox = false
        }
    }

    // Auto-focus toolbar omnibox whenever editing begins (fixes dead/unfocused top bar from Image 2)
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
            if (activeTab.isStartPage) {
                isEditingOmnibox = false
                startSearchFocusTrigger++
            } else {
                val url = activeTab.url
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
        if (q.isNotEmpty()) {
            vm.navigateTo(q)
        }
    }

    BackHandler(enabled = true) {
        when {
            customVideoView != null -> customVideoView?.second?.onCustomViewHidden()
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.backgroundBase)
            .let { if (isFullscreen) it else it.statusBarsPadding().navigationBarsPadding() }
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Optional Top Address Bar
            if (!isFullscreen && settings.addressBarPosition == AddressBarPosition.TOP) {
                BrowserToolbar(
                    activeTab = activeTab,
                    tabsCount = tabs.size,
                    isEditing = isEditingOmnibox && !activeTab.isStartPage,
                    omniboxValue = omniboxValue,
                    compact = settings.compactToolbar,
                    focusRequester = addressFocusRequester,
                    onOmniboxValueChange = {
                        omniboxValue = it
                        vm.updateOmniboxQuery(it.text)
                    },
                    onStartEdit = {
                        if (activeTab.isStartPage) {
                            isEditingOmnibox = false
                            startSearchFocusTrigger++
                        } else {
                            val url = activeTab.url
                            omniboxValue = TextFieldValue(url, TextRange(0, url.length))
                            isEditingOmnibox = true
                        }
                    },
                    onSubmitUrl = { submitToolbarUrl() },
                    onCancelEdit = {
                        isEditingOmnibox = false
                        vm.clearSuggestions()
                    },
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

            // Find in Page Bar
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

            // Main Content Area: Start Page OR Real Chromium WebView
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (activeTab.isStartPage) {
                    StartPageScreen(
                        settings = settings,
                        isPrivate = activeTab.isPrivate,
                        shortcuts = shortcuts,
                        frequentlyVisited = frequentlyVisited,
                        recentlyVisited = recentlyVisited,
                        bookmarks = bookmarks,
                        weather = weather,
                        totalBlocked = totalBlocked,
                        suggestions = suggestions,
                        historySuggestions = historySuggestions,
                        focusSearchTrigger = startSearchFocusTrigger,
                        onSearchFocused = {
                            isEditingOmnibox = false
                        },
                        onQueryChanged = vm::updateOmniboxQuery,
                        onNavigate = { vm.navigateTo(it) },
                        onSelectSearchEngine = { eng ->
                            vm.viewModelScopeUpdateEngine(eng.id)
                        },
                        onRefreshWeather = { city ->
                            vm.updateWeatherCity(city)
                        },
                        onAddShortcut = { title, url, color ->
                            vm.addShortcutAction(title, url, color)
                        },
                        onDeleteShortcut = { vm.deleteShortcutAction(it) },
                        onOpenPanel = { vm.setActivePanel(it) },
                        onOpenPrivateTab = { vm.createNewTab(isPrivate = true) }
                    )
                } else {
                    // Real Android System WebView (Chromium) inside safe SwipeRefreshLayout
                    AndroidView(
                        factory = { ctx ->
                            SwipeRefreshLayout(ctx).apply {
                                layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                setOnRefreshListener {
                                    vm.reloadOrStop(activeTab.id)
                                    isRefreshing = false
                                }
                            }
                        },
                        update = { swipeLayout ->
                            val wv = vm.webViewPool.getWebView(activeTab)
                            swipeLayout.setOnChildScrollUpCallback { _, _ ->
                                wv.canScrollVertically(-1)
                            }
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

                    readerArticle?.let { article ->
                        if (activeTab.isReaderModeActive) {
                            ReaderModeOverlay(
                                article = article,
                                onClose = { vm.toggleReaderMode() }
                            )
                        }
                    }

                    activeTab.safeBrowsingThreatUrl?.let { badUrl ->
                        SafeBrowsingInterstitial(
                            threatUrl = badUrl,
                            onBackToSafety = { vm.goBack() },
                            onProceedAnyway = { vm.proceedPastSafeBrowsingWarning() }
                        )
                    }
                }

                // Toolbar autocomplete dropdown ONLY when browsing a webpage (never overlapping StartPage)
                if (!activeTab.isStartPage && isEditingOmnibox &&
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

                // Pop-up Blocked Banner
                activeTab.lastBlockedPopupUrl?.let {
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
                            text = "Pop-up blocked (${activeTab.blockedPopupsCount})",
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
                            modifier = Modifier
                                .size(18.dp)
                                .clickable {
                                    vm.onTabUpdated(activeTab.id) { t -> t.copy(lastBlockedPopupUrl = null) }
                                }
                        )
                    }
                }

                // Autofill Floating Pill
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
                        if (autofillProfile.email.isNotBlank()) {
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
            if (!isFullscreen && settings.addressBarPosition == AddressBarPosition.BOTTOM) {
                BrowserToolbar(
                    activeTab = activeTab,
                    tabsCount = tabs.size,
                    isEditing = isEditingOmnibox && !activeTab.isStartPage,
                    omniboxValue = omniboxValue,
                    compact = settings.compactToolbar,
                    focusRequester = addressFocusRequester,
                    onOmniboxValueChange = {
                        omniboxValue = it
                        vm.updateOmniboxQuery(it.text)
                    },
                    onStartEdit = {
                        if (activeTab.isStartPage) {
                            isEditingOmnibox = false
                            startSearchFocusTrigger++
                        } else {
                            val url = activeTab.url
                            omniboxValue = TextFieldValue(url, TextRange(0, url.length))
                            isEditingOmnibox = true
                        }
                    },
                    onSubmitUrl = { submitToolbarUrl() },
                    onCancelEdit = {
                        isEditingOmnibox = false
                        vm.clearSuggestions()
                    },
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

        // Fullscreen Exit Pill
        if (isFullscreen) {
            AdaptivePrimaryButton(
                label = "Exit",
                icon = Icons.Rounded.FullscreenExit,
                onClick = { vm.toggleFullscreen() },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
            )
        }

        customVideoView?.let { (videoView, _) ->
            AndroidView(
                factory = { videoView },
                modifier = Modifier.fillMaxSize().background(Color.Black)
            )
        }

        AnimatedVisibility(
            visible = activePanel != ActivePanel.NONE,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            when (activePanel) {
                ActivePanel.TAB_SWITCHER -> TabSwitcherOverlay(
                    tabs = tabs,
                    activeTabId = activeTabId,
                    thumbnails = thumbnails,
                    closedTabs = closedTabs,
                    layoutStyle = settings.tabLayoutStyle,
                    confirmCloseAll = settings.confirmCloseAllTabs,
                    onSelectTab = vm::switchToTab,
                    onDuplicateTab = vm::duplicateTab,
                    onCloseTab = vm::closeTab,
                    onNewTab = { priv -> vm.createNewTab(isPrivate = priv) },
                    onCloseAll = vm::closeAllTabs,
                    onRestoreClosedTab = vm::restoreClosedTab,
                    onClearClosedTabs = { vm.clearClosedTabsAction() },
                    onDismiss = { vm.setActivePanel(ActivePanel.NONE) }
                )

                ActivePanel.BOOKMARKS -> BookmarksScreen(
                    bookmarks = bookmarks,
                    onOpenUrl = { url ->
                        vm.setActivePanel(ActivePanel.NONE)
                        vm.navigateTo(url)
                    },
                    onAddBookmark = { t, u, f -> vm.addBookmarkAction(t, u, f) },
                    onDeleteBookmark = { vm.deleteBookmarkAction(it) },
                    onExportHtml = { vm.repo.exportBookmarksHtml(bookmarks) },
                    onImportHtml = { html -> vm.repo.importBookmarksHtml(html) },
                    onToast = vm::showToast,
                    onClose = { vm.setActivePanel(ActivePanel.NONE) }
                )

                ActivePanel.HISTORY -> HistoryScreen(
                    history = history,
                    onOpenUrl = { url ->
                        vm.setActivePanel(ActivePanel.NONE)
                        vm.navigateTo(url)
                    },
                    onDeleteItem = { vm.deleteHistoryAction(it) },
                    onClearHistory = { since -> vm.clearHistoryAction(since) },
                    onClose = { vm.setActivePanel(ActivePanel.NONE) }
                )

                ActivePanel.DOWNLOADS -> DownloadsScreen(
                    downloads = downloads,
                    onOpenFile = { dl ->
                        if (!vm.downloadManager.openDownloadedFile(dl)) {
                            vm.showToast("Unable to open file")
                        }
                    },
                    onCancelDownload = vm.downloadManager::cancelDownload,
                    onDeleteDownload = { vm.deleteDownloadAction(it) },
                    onClearAll = { vm.clearDownloadsAction() },
                    onClose = { vm.setActivePanel(ActivePanel.NONE) }
                )

                ActivePanel.PASSWORDS -> PasswordManagerScreen(
                    credentials = credentials,
                    autofillProfile = autofillProfile,
                    onSaveCredential = { o, u, p -> vm.vault.saveCredential(o, u, p) },
                    onDeleteCredential = { id -> vm.vault.deleteCredential(id) },
                    onSaveAutofillProfile = { prof -> vm.vault.saveAutofillProfile(prof) },
                    onToast = vm::showToast,
                    onClose = { vm.setActivePanel(ActivePanel.NONE) }
                )

                ActivePanel.BACKGROUND_CUSTOMIZER -> BackgroundCustomizerScreen(
                    config = settings.background,
                    onUpdateConfig = vm::updateBackgroundConfig,
                    onUploadMedia = vm::saveCustomBackgroundMedia,
                    onResetDefault = {
                        vm.updateBackgroundConfig { com.veyra.browser.data.model.BackgroundConfig() }
                        vm.showToast("Background reset to default")
                    },
                    onClose = { vm.setActivePanel(ActivePanel.NONE) }
                )

                ActivePanel.SETTINGS -> SettingsScreen(
                    settings = settings,
                    sitePermissions = sitePermissions,
                    onUpdateSettings = { transform -> vm.updateSettingsAction(transform) },
                    onOpenPanel = vm::setActivePanel,
                    onDeleteSitePermission = { vm.deleteSitePermissionAction(it) },
                    onClearData = vm::clearAllBrowsingData,
                    onResetSettings = {
                        vm.resetSettingsAction()
                        vm.showToast("Settings reset to default")
                    },
                    onClose = { vm.setActivePanel(ActivePanel.NONE) }
                )

                ActivePanel.DEV_TOOLS -> DevToolsSheet(
                    activeUrl = activeTab.url,
                    webView = vm.webViewPool.findWebView(activeTab.id),
                    consoleLogs = consoleLogs,
                    networkLogs = networkLogs,
                    onEvaluateJs = vm::evaluateDevToolsJs,
                    onClearConsole = vm.devTools::clearConsole,
                    onClearNetwork = vm.devTools::clearNetwork,
                    onClose = { vm.setActivePanel(ActivePanel.NONE) }
                )

                ActivePanel.SITE_SHIELD -> {
                    val host = UrlAndSearchUtils.extractHost(activeTab.url).ifBlank { "current-site" }
                    val existing = sitePermissions.firstOrNull { it.origin == host }
                        ?: SitePermissionEntity(origin = host)
                    SiteShieldSheet(
                        url = activeTab.url,
                        blockedCountOnTab = activeTab.blockedAdsCount,
                        permission = existing,
                        onUpdatePermission = { perm ->
                            vm.upsertSitePermissionAction(perm)
                            vm.reloadOrStop()
                        },
                        onResetSite = {
                            vm.deleteSitePermissionAction(existing)
                            vm.reloadOrStop()
                            vm.setActivePanel(ActivePanel.NONE)
                        },
                        onClose = { vm.setActivePanel(ActivePanel.NONE) }
                    )
                }

                ActivePanel.NONE -> Unit
            }
        }

        toastMessage?.let { msg ->
            Snackbar(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 16.dp, start = 16.dp, end = 16.dp)
            ) {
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
                activeTab = activeTab,
                isBookmarked = isBookmarked,
                onNewTab = { showMenuSheet = false; vm.createNewTab(isPrivate = false) },
                onNewPrivateTab = { showMenuSheet = false; vm.createNewTab(isPrivate = true) },
                onDuplicateTab = { showMenuSheet = false; vm.duplicateTab(activeTab.id) },
                onToggleBookmark = { showMenuSheet = false; vm.toggleBookmarkActive() },
                onFindInPage = { showMenuSheet = false; vm.setFindActive(true) },
                onReaderMode = { showMenuSheet = false; vm.toggleReaderMode() },
                onTranslate = { showMenuSheet = false; showTranslateDialog = true },
                onZoomIn = { vm.adjustZoom(10) },
                onZoomOut = { vm.adjustZoom(-10) },
                onZoomReset = { vm.adjustZoom(0, reset = true) },
                onToggleDesktop = { showMenuSheet = false; vm.toggleDesktopMode() },
                onShare = {
                    showMenuSheet = false
                    if (activeTab.url.isNotBlank()) {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, activeTab.title)
                            putExtra(Intent.EXTRA_TEXT, activeTab.url)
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
                    if (activeTab.isTranslated) {
                        item {
                            TextButton(onClick = {
                                showTranslateDialog = false
                                vm.restoreOriginalLanguage()
                            }) {
                                Text("Restore Original Language", color = palette.accentPrimary)
                            }
                        }
                    }
                    items(PageTranslator.SUPPORTED_LANGUAGES.size) { idx ->
                        val lang = PageTranslator.SUPPORTED_LANGUAGES[idx]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showTranslateDialog = false
                                    vm.translateCurrentPage(lang.code)
                                }
                                .padding(vertical = 10.dp, horizontal = 8.dp)
                        ) {
                            Text("${lang.name} (${lang.code})", color = palette.textPrimary)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showTranslateDialog = false }) { Text("Cancel") }
            }
        )
    }

    pendingDownload?.let { dl ->
        AlertDialog(
            onDismissRequest = { vm.confirmPendingDownload(false) },
            title = { Text("Potentially Unsafe File") },
            text = { Text("\"${dl.fileName}\" is an executable or package file. Only download files from sources you trust.") },
            confirmButton = {
                TextButton(onClick = { vm.confirmPendingDownload(true) }) {
                    Text("Download Anyway", color = palette.warning)
                }
            },
            dismissButton = {
                TextButton(onClick = { vm.confirmPendingDownload(false) }) { Text("Cancel") }
            }
        )
    }

    pendingCredential?.let { cred ->
        AlertDialog(
            onDismissRequest = { vm.confirmSaveCredential(false) },
            title = { Text("Save Password?") },
            text = { Text("Save login for ${cred.username} on ${cred.origin} in VEYRA's AES-256 encrypted vault?") },
            confirmButton = {
                TextButton(onClick = { vm.confirmSaveCredential(true) }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { vm.confirmSaveCredential(false) }) { Text("Not Now") }
            }
        )
    }

    pendingPermission?.let { perm ->
        AlertDialog(
            onDismissRequest = { vm.resolvePermissionPrompt(allow = false, remember = false) },
            title = { Text("Site Permission Request") },
            text = { Text("${UrlAndSearchUtils.extractHost(perm.origin)} wants access to your ${perm.permissionType}.") },
            confirmButton = {
                TextButton(onClick = { vm.resolvePermissionPrompt(allow = true, remember = true) }) {
                    Text("Allow")
                }
            },
            dismissButton = {
                TextButton(onClick = { vm.resolvePermissionPrompt(allow = false, remember = true) }) {
                    Text("Block")
                }
            }
        )
    }
}

@Composable
private fun BrowserToolbar(
    activeTab: com.veyra.browser.data.model.BrowserTab,
    tabsCount: Int,
    isEditing: Boolean,
    omniboxValue: TextFieldValue,
    compact: Boolean,
    focusRequester: FocusRequester,
    onOmniboxValueChange: (TextFieldValue) -> Unit,
    onStartEdit: () -> Unit,
    onSubmitUrl: () -> Unit,
    onCancelEdit: () -> Unit,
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = if (compact) 4.dp else 8.dp)
    ) {
        LiquidGlassBox(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 24.dp,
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
                        IconButton(
                            onClick = onBack,
                            enabled = !activeTab.isStartPage,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                Icons.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = if (!activeTab.isStartPage) palette.textPrimary else palette.textMuted,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        if (!compact) {
                            IconButton(
                                onClick = onForward,
                                enabled = activeTab.canGoForward,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.ArrowForward,
                                    contentDescription = "Forward",
                                    tint = if (activeTab.canGoForward) palette.textPrimary else palette.textMuted,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }

                    // Address / Search Pill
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
                                imageVector = if (UrlAndSearchUtils.isSecureUrl(activeTab.url))
                                    Icons.Rounded.Lock else Icons.Rounded.Shield,
                                contentDescription = "Site Shield",
                                tint = if (UrlAndSearchUtils.isSecureUrl(activeTab.url))
                                    palette.success else palette.accentPrimary,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { onShield() }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }

                        if (isEditing) {
                            Box(modifier = Modifier.weight(1f)) {
                                if (omniboxValue.text.isEmpty()) {
                                    Text(
                                        text = "Search or enter URL…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textMuted
                                    )
                                }
                                BasicTextField(
                                    value = omniboxValue,
                                    onValueChange = onOmniboxValueChange,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                                    cursorBrush = SolidColor(palette.accentPrimary),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(
                                        onSearch = { onSubmitUrl() },
                                        onGo = { onSubmitUrl() },
                                        onDone = { onSubmitUrl() },
                                        onSend = { onSubmitUrl() }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(focusRequester)
                                        .onPreviewKeyEvent { event ->
                                            if ((event.key == Key.Enter || event.key == Key.NumPadEnter) &&
                                                event.type == KeyEventType.KeyUp
                                            ) {
                                                onSubmitUrl()
                                                true
                                            } else {
                                                false
                                            }
                                        }
                                )
                            }
                            if (omniboxValue.text.isNotEmpty()) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Clear",
                                    tint = palette.textMuted,
                                    modifier = Modifier
                                        .padding(horizontal = 4.dp)
                                        .size(17.dp)
                                        .clickable { onOmniboxValueChange(TextFieldValue("")) }
                                )
                            } else {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Cancel",
                                    tint = palette.textMuted,
                                    modifier = Modifier
                                        .padding(horizontal = 4.dp)
                                        .size(17.dp)
                                        .clickable { onCancelEdit() }
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.accentPrimary)
                                    .clickable { onSubmitUrl() }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "Go",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = palette.onAccent
                                )
                            }
                        } else {
                            if (activeTab.isStartPage) {
                                Icon(
                                    Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = palette.accentPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = if (activeTab.isStartPage) "Search the web…"
                                else UrlAndSearchUtils.formatDisplayHost(activeTab.url),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (activeTab.isStartPage) palette.textSecondary else palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )

                            if (activeTab.isReaderModeAvailable) {
                                Icon(
                                    Icons.Rounded.AutoStories,
                                    contentDescription = "Reader Mode",
                                    tint = if (activeTab.isReaderModeActive) palette.accentPrimary else palette.textSecondary,
                                    modifier = Modifier
                                        .padding(start = 6.dp)
                                        .size(17.dp)
                                        .clickable { onReader() }
                                )
                            }

                            if (!activeTab.isStartPage) {
                                Icon(
                                    imageVector = if (activeTab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                    contentDescription = "Reload",
                                    tint = palette.textSecondary,
                                    modifier = Modifier
                                        .padding(start = 6.dp)
                                        .size(17.dp)
                                        .clickable { onReloadOrStop() }
                                )
                            }
                        }
                    }

                    if (!isEditing) {
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(onClick = onHome, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Rounded.Home,
                                contentDescription = "Home",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        // Adaptive Background-Matched Tab Switcher Pill
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.accentPrimary)
                                .clickable { onTabs() }
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$tabsCount",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.onAccent
                            )
                        }

                        IconButton(onClick = onMenu, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Rounded.MoreVert,
                                contentDescription = "Menu",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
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
    activeTab: com.veyra.browser.data.model.BrowserTab,
    isBookmarked: Boolean,
    onNewTab: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onDuplicateTab: () -> Unit,
    onToggleBookmark: () -> Unit,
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
        MenuAction(Icons.Rounded.ContentCopy, "Duplicate", onClick = onDuplicateTab),
        MenuAction(
            if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
            if (isBookmarked) "Bookmarked" else "Bookmark",
            isBookmarked,
            onToggleBookmark
        ),
        MenuAction(Icons.Rounded.Search, "Find in Page", onClick = onFindInPage),
        MenuAction(Icons.Rounded.AutoStories, "Reader Mode", activeTab.isReaderModeActive, onReaderMode),
        MenuAction(Icons.Rounded.Translate, "Translate", activeTab.isTranslated, onTranslate),
        MenuAction(Icons.Rounded.DesktopWindows, "Desktop Site", activeTab.isDesktopMode, onToggleDesktop),
        MenuAction(Icons.Rounded.Fullscreen, "Fullscreen", onClick = onFullscreen),
        MenuAction(Icons.Rounded.Share, "Share", onClick = onShare),
        MenuAction(Icons.Rounded.Bookmark, "Bookmarks", onClick = { onOpenPanel(ActivePanel.BOOKMARKS) }),
        MenuAction(Icons.Rounded.History, "History", onClick = { onOpenPanel(ActivePanel.HISTORY) }),
        MenuAction(Icons.Rounded.Download, "Downloads", onClick = { onOpenPanel(ActivePanel.DOWNLOADS) }),
        MenuAction(Icons.Rounded.Key, "Passwords", onClick = { onOpenPanel(ActivePanel.PASSWORDS) }),
        MenuAction(Icons.Rounded.Code, "DevTools", onClick = { onOpenPanel(ActivePanel.DEV_TOOLS) }),
        MenuAction(Icons.Rounded.Wallpaper, "Backgrounds", onClick = { onOpenPanel(ActivePanel.BACKGROUND_CUSTOMIZER) }),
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
                IconButton(onClick = onZoomOut) {
                    Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out", tint = palette.textPrimary)
                }
                Text(
                    text = "${activeTab.zoomPercent}%",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.accentPrimary,
                    modifier = Modifier.clickable { onZoomReset() }.padding(horizontal = 6.dp)
                )
                IconButton(onClick = onZoomIn) {
                    Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in", tint = palette.textPrimary)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            contentPadding = PaddingValues(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.height(330.dp)
        ) {
            items(actions) { item ->
                val bg = if (item.highlighted) palette.accentPrimary else Color.Black.copy(alpha = 0.26f)
                val fg = if (item.highlighted) palette.onAccent else palette.textPrimary
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(bg)
                        .border(
                            1.dp,
                            if (item.highlighted) Color.White.copy(alpha = 0.35f) else palette.hairline,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { item.onClick() }
                        .padding(vertical = 12.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = fg,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (item.highlighted) FontWeight.Bold else FontWeight.Medium
                        ),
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
            if (query.isEmpty()) {
                Text("Find in page…", color = palette.textMuted, style = MaterialTheme.typography.bodyMedium)
            }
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
        IconButton(onClick = onPrev, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Previous", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onNext, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Next", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = "Close find", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
        }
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
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1A0710))
            .padding(24.dp),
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
            Text(
                text = "VEYRA Safe Browsing blocked navigation to:\n$threatUrl",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                textAlign = TextAlign.Center
            )
            AdaptivePrimaryButton(
                label = "Back to Safety",
                onClick = onBackToSafety,
                modifier = Modifier.fillMaxWidth()
            )
            TextButton(onClick = onProceedAnyway) {
                Text("Proceed Anyway (Unsafe)", color = palette.danger)
            }
        }
    }
}
