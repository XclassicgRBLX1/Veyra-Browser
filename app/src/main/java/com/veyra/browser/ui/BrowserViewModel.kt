package com.veyra.browser.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.view.View
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.veyra.browser.VeyraApplication
import com.veyra.browser.data.local.BookmarkEntity
import com.veyra.browser.data.local.DownloadEntity
import com.veyra.browser.data.local.HistoryEntity
import com.veyra.browser.data.local.ShortcutEntity
import com.veyra.browser.data.local.SitePermissionEntity
import com.veyra.browser.data.model.AutofillProfile
import com.veyra.browser.data.model.BackgroundConfig
import com.veyra.browser.data.model.BrowserSettings
import com.veyra.browser.data.model.BrowserTab
import com.veyra.browser.data.model.ClosedTabRecord
import com.veyra.browser.data.model.ReaderArticle
import com.veyra.browser.data.model.SavedCredential
import com.veyra.browser.data.model.SearchEngine
import com.veyra.browser.data.model.StartupBehavior
import com.veyra.browser.data.model.WeatherData
import com.veyra.browser.engine.AutofillScripts
import com.veyra.browser.engine.BlockCategory
import com.veyra.browser.engine.DevToolsBridge
import com.veyra.browser.engine.PageTranslator
import com.veyra.browser.engine.ReaderModeExtractor
import com.veyra.browser.engine.SafeBrowsingGuard
import com.veyra.browser.engine.UrlAndSearchUtils
import com.veyra.browser.engine.VeyraDownloadManager
import com.veyra.browser.engine.VeyraWebViewPool
import com.veyra.browser.engine.WebViewCallbacks
import com.veyra.browser.rust.AdaptivePaletteColors
import com.veyra.browser.rust.VeyraNative
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

enum class ActivePanel {
    NONE,
    TAB_SWITCHER,
    BOOKMARKS,
    HISTORY,
    DOWNLOADS,
    PASSWORDS,
    SETTINGS,
    BACKGROUND_CUSTOMIZER,
    DEV_TOOLS,
    SITE_SHIELD
}

data class PendingDownloadPrompt(
    val tabId: String,
    val url: String,
    val fileName: String,
    val userAgent: String,
    val contentDisposition: String?,
    val mimeType: String?
)

data class PendingCredentialPrompt(
    val origin: String,
    val username: String,
    val password: String
)

data class PendingSitePermissionPrompt(
    val origin: String,
    val permissionType: String,
    val onDecision: (allow: Boolean, remember: Boolean) -> Unit
)

data class FindInPageState(
    val active: Boolean = false,
    val query: String = "",
    val activeMatch: Int = 0,
    val totalMatches: Int = 0
)

class BrowserViewModel(application: Application) : AndroidViewModel(application), WebViewCallbacks {

    private val app = application as VeyraApplication
    val settingsRepo = app.settingsRepository
    val repo = app.browserRepository
    val vault = app.credentialVault

    val devTools = DevToolsBridge()
    val webViewPool = VeyraWebViewPool(application, devTools, this)
    val downloadManager = VeyraDownloadManager(application, repo, viewModelScope)

    val settings: StateFlow<BrowserSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, BrowserSettings())

    val totalBlocked: StateFlow<Pair<Long, Long>> = settingsRepo.totalBlockedFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0L to 0L)

    val closedTabs: StateFlow<List<ClosedTabRecord>> = settingsRepo.closedTabsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val bookmarks: StateFlow<List<BookmarkEntity>> = repo.bookmarks
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val history: StateFlow<List<HistoryEntity>> = repo.history
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val frequentlyVisited: StateFlow<List<HistoryEntity>> = repo.frequentlyVisited
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val recentlyVisited: StateFlow<List<HistoryEntity>> = repo.recentlyVisited
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val downloads: StateFlow<List<DownloadEntity>> = repo.downloads
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val sitePermissions: StateFlow<List<SitePermissionEntity>> = repo.sitePermissions
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val shortcuts: StateFlow<List<ShortcutEntity>> = repo.shortcuts
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val savedCredentials: StateFlow<List<SavedCredential>> = vault.credentials
    val autofillProfile: StateFlow<AutofillProfile> = vault.autofillProfile

    private val _tabs = MutableStateFlow(listOf(createStartTab(isPrivate = false)))
    val tabs: StateFlow<List<BrowserTab>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow(_tabs.value.first().id)
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    private val _thumbnails = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    val thumbnails: StateFlow<Map<String, Bitmap>> = _thumbnails.asStateFlow()

    private val _activePanel = MutableStateFlow(ActivePanel.NONE)
    val activePanel: StateFlow<ActivePanel> = _activePanel.asStateFlow()

    private val _isFullscreen = MutableStateFlow(false)
    val isFullscreen: StateFlow<Boolean> = _isFullscreen.asStateFlow()

    private val _customVideoView = MutableStateFlow<Pair<View, WebChromeClient.CustomViewCallback>?>(null)
    val customVideoView: StateFlow<Pair<View, WebChromeClient.CustomViewCallback>?> = _customVideoView.asStateFlow()

    private val _readerArticle = MutableStateFlow<ReaderArticle?>(null)
    val readerArticle: StateFlow<ReaderArticle?> = _readerArticle.asStateFlow()

    private val _findState = MutableStateFlow(FindInPageState())
    val findState: StateFlow<FindInPageState> = _findState.asStateFlow()

    private val _weather = MutableStateFlow<WeatherData?>(null)
    val weather: StateFlow<WeatherData?> = _weather.asStateFlow()

    private val _adaptivePalette = MutableStateFlow<AdaptivePaletteColors?>(null)
    val adaptivePalette: StateFlow<AdaptivePaletteColors?> = _adaptivePalette.asStateFlow()

    private val _suggestions = MutableStateFlow<List<String>>(emptyList())
    val suggestions: StateFlow<List<String>> = _suggestions.asStateFlow()

    private val _historySuggestions = MutableStateFlow<List<HistoryEntity>>(emptyList())
    val historySuggestions: StateFlow<List<HistoryEntity>> = _historySuggestions.asStateFlow()

    private val _pendingDownload = MutableStateFlow<PendingDownloadPrompt?>(null)
    val pendingDownload: StateFlow<PendingDownloadPrompt?> = _pendingDownload.asStateFlow()

    private val _pendingCredential = MutableStateFlow<PendingCredentialPrompt?>(null)
    val pendingCredential: StateFlow<PendingCredentialPrompt?> = _pendingCredential.asStateFlow()

    private val _autofillCandidates = MutableStateFlow<List<SavedCredential>>(emptyList())
    val autofillCandidates: StateFlow<List<SavedCredential>> = _autofillCandidates.asStateFlow()

    private val _pendingPermission = MutableStateFlow<PendingSitePermissionPrompt?>(null)
    val pendingPermission: StateFlow<PendingSitePermissionPrompt?> = _pendingPermission.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private var suggestionJob: Job? = null
    private var fileChooserCallback: ValueCallback<Array<Uri>>? = null
    var onLaunchFilePicker: ((Intent) -> Unit)? = null

    init {
        viewModelScope.launch {
            repo.ensureDefaultShortcuts()
            val initialSettings = settingsRepo.settingsFlow.first()
            webViewPool.updateSettings(initialSettings)
            handleStartup(initialSettings)

            settingsRepo.settingsFlow.collect { latest ->
                webViewPool.updateSettings(latest)
            }
        }
        viewModelScope.launch {
            repo.sitePermissions.collect { list ->
                list.forEach { webViewPool.cacheSitePermission(it) }
            }
        }
        viewModelScope.launch {
            settingsRepo.settingsFlow.collect { latest ->
                if (latest.widgets.showWeather) {
                    refreshWeather(latest.widgets.weatherCity)
                }
                if (latest.autoMatchBackgroundButtons) {
                    val extracted = withContext(Dispatchers.IO) {
                        VeyraNative.extractPaletteForBackground(app, latest.background)
                    }
                    _adaptivePalette.value = extracted
                } else {
                    _adaptivePalette.value = null
                }
            }
        }
    }

    private suspend fun handleStartup(s: BrowserSettings) {
        when (s.startupBehavior) {
            StartupBehavior.START_PAGE -> Unit
            StartupBehavior.CUSTOM_URL -> {
                if (s.customHomepageUrl.isNotBlank()) {
                    navigateTo(s.customHomepageUrl)
                }
            }
            StartupBehavior.RESTORE_TABS -> {
                val urls = settingsRepo.readSessionUrls()
                if (urls.isNotEmpty()) {
                    val restored = urls.mapIndexed { idx, url ->
                        BrowserTab(
                            id = UUID.randomUUID().toString(),
                            title = UrlAndSearchUtils.formatDisplayHost(url),
                            url = url,
                            isPrivate = false,
                            isStartPage = false,
                            zoomPercent = s.defaultZoomPercent
                        )
                    }
                    _tabs.value = restored
                    _activeTabId.value = restored.first().id
                }
            }
        }
    }

    val activeTab: BrowserTab
        get() = _tabs.value.firstOrNull { it.id == _activeTabId.value } ?: _tabs.value.first()

    fun setActivePanel(panel: ActivePanel) {
        _activePanel.value = panel
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun refreshWeather(city: String) {
        viewModelScope.launch {
            val data = repo.fetchWeather(city)
            if (data != null) _weather.value = data
        }
    }

    fun createNewTab(
        url: String = "",
        isPrivate: Boolean = false,
        inBackground: Boolean = false
    ) {
        val s = settings.value
        val newTab = if (url.isBlank()) {
            createStartTab(isPrivate, s.defaultZoomPercent)
        } else {
            val resolved = UrlAndSearchUtils.resolveInputToUrl(url, s.activeSearchEngine, s.httpsFirstEnabled)
            BrowserTab(
                id = UUID.randomUUID().toString(),
                title = UrlAndSearchUtils.formatDisplayHost(resolved),
                url = resolved,
                isPrivate = isPrivate,
                isStartPage = false,
                zoomPercent = s.defaultZoomPercent
            )
        }
        _tabs.update { it + newTab }
        if (!inBackground) {
            _activeTabId.value = newTab.id
            _activePanel.value = ActivePanel.NONE
            _readerArticle.value = null
            _autofillCandidates.value = emptyList()
        }
        persistSession()
    }

    fun duplicateTab(tabId: String) {
        val source = _tabs.value.firstOrNull { it.id == tabId } ?: return
        val copy = source.copy(
            id = UUID.randomUUID().toString(),
            isLoading = false,
            progress = 0,
            lastAccessedAt = System.currentTimeMillis()
        )
        _tabs.update { current ->
            val idx = current.indexOfFirst { it.id == tabId }
            if (idx >= 0) current.toMutableList().apply { add(idx + 1, copy) } else current + copy
        }
        _activeTabId.value = copy.id
        _activePanel.value = ActivePanel.NONE
        persistSession()
    }

    fun switchToTab(tabId: String) {
        _tabs.update { list ->
            list.map {
                if (it.id == tabId) it.copy(lastAccessedAt = System.currentTimeMillis(), isHibernated = false)
                else it
            }
        }
        _activeTabId.value = tabId
        _activePanel.value = ActivePanel.NONE
        _readerArticle.value = null
        _autofillCandidates.value = emptyList()
        maybeHibernateOldTabs()
    }

    fun closeTab(tabId: String) {
        val current = _tabs.value
        val target = current.firstOrNull { it.id == tabId } ?: return
        if (!target.isPrivate && !target.isStartPage && target.url.isNotBlank()) {
            viewModelScope.launch {
                settingsRepo.pushClosedTab(
                    ClosedTabRecord(
                        id = target.id,
                        title = target.title,
                        url = target.url,
                        isPrivate = false,
                        closedAt = System.currentTimeMillis()
                    )
                )
            }
        }

        webViewPool.destroyTab(tabId)
        _thumbnails.update { it - tabId }

        val remaining = current.filterNot { it.id == tabId }
        if (remaining.isEmpty()) {
            val fresh = createStartTab(isPrivate = false, zoom = settings.value.defaultZoomPercent)
            _tabs.value = listOf(fresh)
            _activeTabId.value = fresh.id
        } else {
            _tabs.value = remaining
            if (_activeTabId.value == tabId) {
                _activeTabId.value = remaining.last().id
            }
        }
        persistSession()
    }

    fun closeAllTabs(privateOnly: Boolean = false) {
        val current = _tabs.value
        current.filter { !privateOnly || it.isPrivate }.forEach { tab ->
            webViewPool.destroyTab(tab.id)
        }
        val remaining = if (privateOnly) current.filterNot { it.isPrivate } else emptyList()
        if (remaining.isEmpty()) {
            val fresh = createStartTab(isPrivate = false, zoom = settings.value.defaultZoomPercent)
            _tabs.value = listOf(fresh)
            _activeTabId.value = fresh.id
        } else {
            _tabs.value = remaining
            if (remaining.none { it.id == _activeTabId.value }) {
                _activeTabId.value = remaining.last().id
            }
        }
        persistSession()
    }

    fun restoreClosedTab(record: ClosedTabRecord) {
        viewModelScope.launch {
            settingsRepo.removeClosedTab(record.id)
        }
        createNewTab(url = record.url, isPrivate = false, inBackground = false)
    }

    fun navigateTo(input: String, tabId: String = _activeTabId.value) {
        val s = settings.value
        val resolved = UrlAndSearchUtils.resolveInputToUrl(input, s.activeSearchEngine, s.httpsFirstEnabled)
        if (resolved.isBlank()) return

        if (s.safeBrowsingEnabled) {
            val check = SafeBrowsingGuard.assessUrl(resolved)
            if (check.isDangerous) {
                onTabUpdated(tabId) {
                    it.copy(isStartPage = false, safeBrowsingThreatUrl = resolved, isLoading = false)
                }
                return
            }
        }

        _suggestions.value = emptyList()
        _historySuggestions.value = emptyList()
        suggestionJob?.cancel()
        _readerArticle.value = null
        _autofillCandidates.value = emptyList()

        onTabUpdated(tabId) {
            it.copy(
                url = resolved,
                title = UrlAndSearchUtils.formatDisplayHost(resolved),
                isStartPage = false,
                isLoading = true,
                progress = 10,
                isReaderModeActive = false,
                isTranslated = false,
                safeBrowsingThreatUrl = null
            )
        }
        if (webViewPool.hasWebView(tabId)) {
            webViewPool.loadUrl(tabId, resolved)
        }
        persistSession()
    }

    fun goHome(tabId: String = _activeTabId.value) {
        _readerArticle.value = null
        _autofillCandidates.value = emptyList()
        onTabUpdated(tabId) {
            it.copy(
                isStartPage = true,
                title = if (it.isPrivate) "Private Tab" else "New Tab",
                url = "",
                isLoading = false,
                progress = 0,
                isReaderModeActive = false,
                safeBrowsingThreatUrl = null
            )
        }
        persistSession()
    }

    fun goBack(tabId: String = _activeTabId.value): Boolean {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return false
        if (tab.isReaderModeActive) {
            onTabUpdated(tabId) { it.copy(isReaderModeActive = false) }
            _readerArticle.value = null
            return true
        }
        if (tab.isStartPage) return false
        val wv = webViewPool.findWebView(tabId)
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
            return true
        }
        goHome(tabId)
        return true
    }

    fun goForward(tabId: String = _activeTabId.value) {
        val wv = webViewPool.findWebView(tabId) ?: return
        if (wv.canGoForward()) wv.goForward()
    }

    fun reloadOrStop(tabId: String = _activeTabId.value) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        if (tab.isStartPage) return
        val wv = webViewPool.findWebView(tabId) ?: return
        if (tab.isLoading) wv.stopLoading() else wv.reload()
    }

    fun toggleDesktopMode(tabId: String = _activeTabId.value) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        val next = !tab.isDesktopMode
        onTabUpdated(tabId) { it.copy(isDesktopMode = next) }
        webViewPool.applyDesktopMode(tabId, next)
    }

    fun adjustZoom(deltaPercent: Int, reset: Boolean = false, tabId: String = _activeTabId.value) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        val target = if (reset) settings.value.defaultZoomPercent else (tab.zoomPercent + deltaPercent).coerceIn(50, 200)
        onTabUpdated(tabId) { it.copy(zoomPercent = target) }
        webViewPool.applyZoom(tabId, target)
    }

    fun toggleReaderMode(tabId: String = _activeTabId.value) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        if (tab.isReaderModeActive) {
            onTabUpdated(tabId) { it.copy(isReaderModeActive = false) }
            _readerArticle.value = null
            return
        }
        val wv = webViewPool.findWebView(tabId) ?: return
        wv.evaluateJavascript(ReaderModeExtractor.EXTRACT_ARTICLE_JS) { raw ->
            val article = ReaderModeExtractor.parseExtractedJson(raw)
            if (article != null) {
                _readerArticle.value = article
                onTabUpdated(tabId) { it.copy(isReaderModeActive = true) }
            } else {
                showToast("Reader view isn't available for this page")
            }
        }
    }

    fun translateCurrentPage(targetLangCode: String, tabId: String = _activeTabId.value) {
        val wv = webViewPool.findWebView(tabId) ?: return
        viewModelScope.launch {
            onTabUpdated(tabId) { it.copy(isLoading = true) }
            val ok = PageTranslator.translateActivePage(wv, targetLangCode)
            onTabUpdated(tabId) {
                it.copy(
                    isLoading = false,
                    isTranslated = ok,
                    translatedLanguage = if (ok) targetLangCode else null
                )
            }
            showToast(if (ok) "Page translated" else "Could not translate page")
        }
    }

    fun restoreOriginalLanguage(tabId: String = _activeTabId.value) {
        val wv = webViewPool.findWebView(tabId) ?: return
        wv.evaluateJavascript(PageTranslator.RESTORE_ORIGINAL_JS, null)
        onTabUpdated(tabId) { it.copy(isTranslated = false, translatedLanguage = null) }
    }

    fun toggleBookmarkActive() {
        val tab = activeTab
        if (tab.isStartPage || tab.url.isBlank()) return
        viewModelScope.launch {
            val added = repo.toggleBookmark(tab.title, tab.url)
            showToast(if (added) "Bookmark saved" else "Bookmark removed")
        }
    }

    fun clearSuggestions() {
        suggestionJob?.cancel()
        _suggestions.value = emptyList()
        _historySuggestions.value = emptyList()
    }

    fun updateOmniboxQuery(query: String) {
        suggestionJob?.cancel()
        val s = settings.value
        if (query.trim().length < 2) {
            _suggestions.value = emptyList()
            _historySuggestions.value = emptyList()
            return
        }
        suggestionJob = viewModelScope.launch {
            delay(180)
            _historySuggestions.value = repo.searchHistory(query)
            if (s.searchSuggestionsEnabled) {
                _suggestions.value = UrlAndSearchUtils.fetchSuggestions(query, s.activeSearchEngine)
            } else {
                _suggestions.value = emptyList()
            }
        }
    }

    fun toggleFullscreen() {
        _isFullscreen.value = !_isFullscreen.value
    }

    fun setFindActive(active: Boolean) {
        val wv = webViewPool.findWebView(_activeTabId.value)
        if (!active) {
            wv?.clearMatches()
            _findState.value = FindInPageState()
        } else {
            _findState.update { it.copy(active = true) }
        }
    }

    fun updateFindQuery(query: String) {
        val wv = webViewPool.findWebView(_activeTabId.value)
        _findState.update { it.copy(query = query) }
        if (wv == null || query.isBlank()) {
            wv?.clearMatches()
            _findState.update { it.copy(activeMatch = 0, totalMatches = 0) }
            return
        }
        wv.setFindListener { activeMatchOrdinal, numberOfMatches, isDoneCounting ->
            if (isDoneCounting) {
                _findState.update {
                    it.copy(
                        activeMatch = if (numberOfMatches > 0) activeMatchOrdinal + 1 else 0,
                        totalMatches = numberOfMatches
                    )
                }
            }
        }
        wv.findAllAsync(query)
    }

    fun findNext(forward: Boolean) {
        webViewPool.findWebView(_activeTabId.value)?.findNext(forward)
    }

    fun evaluateDevToolsJs(script: String, onResult: (String) -> Unit) {
        val wv = webViewPool.findWebView(_activeTabId.value)
        if (wv == null) {
            onResult("No active web page")
            return
        }
        devTools.logConsole("LOG", "> $script", "DevTools REPL", 0)
        wv.evaluateJavascript(script) { raw ->
            val clean = DevToolsBridge.unquoteJsString(raw)
            devTools.logConsole("LOG", "< $clean", "DevTools REPL", 0)
            onResult(clean)
        }
    }

    fun confirmPendingDownload(allow: Boolean) {
        val pending = _pendingDownload.value ?: return
        _pendingDownload.value = null
        if (!allow) return
        val tab = _tabs.value.firstOrNull { it.id == pending.tabId }
        downloadManager.enqueueDownload(
            url = pending.url,
            userAgent = pending.userAgent,
            contentDisposition = pending.contentDisposition,
            mimeType = pending.mimeType,
            isPrivate = tab?.isPrivate == true
        )
        showToast("Downloading ${pending.fileName}")
    }

    fun confirmSaveCredential(save: Boolean) {
        val pending = _pendingCredential.value ?: return
        _pendingCredential.value = null
        if (save) {
            vault.saveCredential(pending.origin, pending.username, pending.password)
            showToast("Password saved to VEYRA Vault")
        }
    }

    fun applyAutofillCredential(credential: SavedCredential) {
        val wv = webViewPool.findWebView(_activeTabId.value) ?: return
        AutofillScripts.fillCredential(wv, credential)
        _autofillCandidates.value = emptyList()
    }

    fun applyAutofillProfile() {
        val wv = webViewPool.findWebView(_activeTabId.value) ?: return
        AutofillScripts.fillProfile(wv, autofillProfile.value)
        _autofillCandidates.value = emptyList()
    }

    fun dismissAutofillBar() {
        _autofillCandidates.value = emptyList()
    }

    fun resolvePermissionPrompt(allow: Boolean, remember: Boolean) {
        val prompt = _pendingPermission.value ?: return
        _pendingPermission.value = null
        prompt.onDecision(allow, remember)
        if (remember) {
            val host = UrlAndSearchUtils.extractHost(prompt.origin)
            if (host.isNotBlank()) {
                viewModelScope.launch {
                    val perm = repo.getOrDefaultSitePermission(host)
                    val policy = if (allow) com.veyra.browser.data.model.PermissionPolicy.ALLOW
                    else com.veyra.browser.data.model.PermissionPolicy.BLOCK
                    val updated = when {
                        prompt.permissionType.contains("Location", true) -> perm.copy(locationPolicy = policy)
                        prompt.permissionType.contains("Camera", true) -> perm.copy(cameraPolicy = policy)
                        prompt.permissionType.contains("Microphone", true) -> perm.copy(micPolicy = policy)
                        else -> perm
                    }
                    repo.upsertSitePermission(updated)
                }
            }
        }
    }

    fun proceedPastSafeBrowsingWarning(tabId: String = _activeTabId.value) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        val threatUrl = tab.safeBrowsingThreatUrl ?: return
        onTabUpdated(tabId) { it.copy(safeBrowsingThreatUrl = null) }
        webViewPool.loadUrl(tabId, threatUrl)
    }

    fun allowBlockedPopupOnce(tabId: String = _activeTabId.value) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        val url = tab.lastBlockedPopupUrl
        onTabUpdated(tabId) { it.copy(lastBlockedPopupUrl = null) }
        if (!url.isNullOrBlank()) {
            createNewTab(url = url, isPrivate = tab.isPrivate, inBackground = false)
        }
    }

    fun saveCustomBackgroundMedia(uri: Uri, isVideo: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val ext = if (isVideo) "mp4" else "jpg"
            val dir = File(app.filesDir, "backgrounds").apply { mkdirs() }
            val dest = File(dir, "custom_bg_${System.currentTimeMillis()}.$ext")
            val copied = runCatching {
                app.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(dest).use { output -> input.copyTo(output) }
                }
                true
            }.getOrDefault(false)
            if (copied) {
                settingsRepo.updateSettings { s ->
                    s.copy(
                        background = if (isVideo) {
                            s.background.copy(
                                type = com.veyra.browser.data.model.BackgroundType.VIDEO,
                                customVideoPath = dest.absolutePath
                            )
                        } else {
                            s.background.copy(
                                type = com.veyra.browser.data.model.BackgroundType.CUSTOM_IMAGE,
                                customImagePath = dest.absolutePath
                            )
                        }
                    )
                }
                showToast(if (isVideo) "Video background applied" else "Custom wallpaper applied")
            }
        }
    }

    fun updateBackgroundConfig(transform: (BackgroundConfig) -> BackgroundConfig) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(background = transform(it.background)) }
        }
    }

    fun updateSettingsAction(transform: (BrowserSettings) -> BrowserSettings) {
        viewModelScope.launch { settingsRepo.updateSettings(transform) }
    }

    fun resetSettingsAction() {
        viewModelScope.launch { settingsRepo.resetSettings() }
    }

    fun viewModelScopeUpdateEngine(engineId: String) {
        viewModelScope.launch { settingsRepo.updateSettings { it.copy(selectedSearchEngineId = engineId) } }
    }

    fun updateWeatherCity(city: String) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(widgets = it.widgets.copy(weatherCity = city)) }
            refreshWeather(city)
        }
    }

    fun addShortcutAction(title: String, url: String, colorHex: Long) {
        viewModelScope.launch { repo.addShortcut(title, url, colorHex) }
    }

    fun deleteShortcutAction(shortcut: ShortcutEntity) {
        viewModelScope.launch { repo.deleteShortcut(shortcut) }
    }

    fun clearClosedTabsAction() {
        viewModelScope.launch { settingsRepo.clearClosedTabs() }
    }

    fun addBookmarkAction(title: String, url: String, folder: String) {
        viewModelScope.launch { repo.addBookmark(title, url, folder) }
    }

    fun deleteBookmarkAction(bookmark: BookmarkEntity) {
        viewModelScope.launch { repo.deleteBookmark(bookmark) }
    }

    fun deleteHistoryAction(entry: HistoryEntity) {
        viewModelScope.launch { repo.deleteHistoryItem(entry) }
    }

    fun clearHistoryAction(sinceMs: Long) {
        viewModelScope.launch { repo.clearHistorySince(sinceMs) }
    }

    fun deleteDownloadAction(download: DownloadEntity) {
        viewModelScope.launch { repo.deleteDownload(download) }
    }

    fun clearDownloadsAction() {
        viewModelScope.launch { repo.clearDownloads() }
    }

    fun upsertSitePermissionAction(permission: SitePermissionEntity) {
        viewModelScope.launch { repo.upsertSitePermission(permission) }
    }

    fun deleteSitePermissionAction(permission: SitePermissionEntity) {
        viewModelScope.launch { repo.deleteSitePermission(permission) }
    }

    fun clearAllBrowsingData(
        clearHistory: Boolean,
        clearCookies: Boolean,
        clearCache: Boolean,
        clearDownloads: Boolean
    ) {
        viewModelScope.launch {
            if (clearHistory) repo.clearHistorySince(0L)
            if (clearDownloads) repo.clearDownloads()
            if (clearCache || clearCookies) {
                withContext(Dispatchers.Main) {
                    webViewPool.clearBrowsingCache(includeCookies = clearCookies)
                }
            }
            showToast("Browsing data cleared")
        }
    }

    fun handleFileChooserResult(uris: Array<Uri>?) {
        fileChooserCallback?.onReceiveValue(uris)
        fileChooserCallback = null
    }

    fun onAppBackgroundedOrExiting() {
        val s = settings.value
        if (s.clearHistoryOnExit) {
            viewModelScope.launch { repo.clearHistorySince(0L) }
        }
        if (s.clearCookiesOnExit) {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
        persistSession()
    }

    private fun persistSession() {
        viewModelScope.launch {
            val urls = _tabs.value.filter { !it.isPrivate && !it.isStartPage && it.url.isNotBlank() }
                .map { it.url }
            settingsRepo.saveSessionUrls(urls)
        }
    }

    private fun maybeHibernateOldTabs() {
        if (!settings.value.autoHibernateInactiveTabs) return
        val current = _tabs.value
        if (current.size <= 6) return
        val active = _activeTabId.value
        val candidates = current.filter { it.id != active && !it.isStartPage && !it.isHibernated }
            .sortedBy { it.lastAccessedAt }
        val toHibernate = candidates.take((current.size - 6).coerceAtLeast(0))
        toHibernate.forEach { tab ->
            webViewPool.hibernateTab(tab.id)
            onTabUpdated(tab.id) { it.copy(isHibernated = true) }
        }
    }

    private fun createStartTab(isPrivate: Boolean, zoom: Int = 100): BrowserTab = BrowserTab(
        id = UUID.randomUUID().toString(),
        title = if (isPrivate) "Private Tab" else "New Tab",
        url = "",
        isPrivate = isPrivate,
        isStartPage = true,
        zoomPercent = zoom
    )

    // --- WebViewCallbacks ---
    override fun onTabUpdated(tabId: String, updater: (BrowserTab) -> BrowserTab) {
        _tabs.update { list -> list.map { if (it.id == tabId) updater(it) else it } }
    }

    override fun onPageVisited(tabId: String, title: String, url: String) {
        viewModelScope.launch { repo.recordVisit(title, url) }
    }

    override fun onBlockedResource(tabId: String, category: BlockCategory) {
        onTabUpdated(tabId) { it.copy(blockedAdsCount = it.blockedAdsCount + 1) }
        viewModelScope.launch {
            when (category) {
                BlockCategory.AD -> settingsRepo.incrementBlockedCounters(adsDelta = 1L)
                BlockCategory.TRACKER -> settingsRepo.incrementBlockedCounters(trackersDelta = 1L)
                BlockCategory.NONE -> Unit
            }
        }
    }

    override fun onOpenNewTab(url: String, isPrivate: Boolean, inBackground: Boolean) {
        viewModelScope.launch(Dispatchers.Main) {
            createNewTab(url = url, isPrivate = isPrivate, inBackground = inBackground)
        }
    }

    override fun onDownloadRequested(
        tabId: String,
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimeType: String?
    ) {
        val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
        if (settings.value.askBeforeDangerousDownloads && SafeBrowsingGuard.isDangerousFileName(fileName)) {
            _pendingDownload.value = PendingDownloadPrompt(
                tabId = tabId,
                url = url,
                fileName = fileName,
                userAgent = userAgent,
                contentDisposition = contentDisposition,
                mimeType = mimeType
            )
            return
        }
        val tab = _tabs.value.firstOrNull { it.id == tabId }
        downloadManager.enqueueDownload(url, userAgent, contentDisposition, mimeType, tab?.isPrivate == true)
        showToast("Downloading $fileName")
    }

    override fun onShowFileChooser(
        callback: ValueCallback<Array<Uri>>,
        params: WebChromeClient.FileChooserParams
    ): Boolean {
        fileChooserCallback?.onReceiveValue(null)
        fileChooserCallback = callback
        return runCatching {
            onLaunchFilePicker?.invoke(params.createIntent())
            true
        }.getOrElse {
            fileChooserCallback = null
            false
        }
    }

    override fun onSitePermissionPrompt(
        origin: String,
        permissionType: String,
        onDecision: (allow: Boolean, remember: Boolean) -> Unit
    ) {
        _pendingPermission.value = PendingSitePermissionPrompt(origin, permissionType, onDecision)
    }

    override fun onCredentialCaptured(origin: String, username: String, password: String) {
        val existing = vault.findForOrigin(origin)
        if (existing.any { it.username == username && it.password == password }) return
        _pendingCredential.value = PendingCredentialPrompt(origin, username, password)
    }

    override fun onLoginFieldFocused(origin: String) {
        val matches = vault.findForOrigin(origin)
        if (matches.isNotEmpty() || autofillProfile.value.email.isNotBlank()) {
            _autofillCandidates.value = matches
        }
    }

    override fun onEnterCustomFullscreen(view: View, callback: WebChromeClient.CustomViewCallback) {
        _customVideoView.value = view to callback
    }

    override fun onExitCustomFullscreen() {
        _customVideoView.value = null
    }

    override fun onThumbnailCaptured(tabId: String, bitmap: Bitmap) {
        _thumbnails.update { it + (tabId to bitmap) }
    }

    override fun onCleared() {
        webViewPool.destroyAll()
        super.onCleared()
    }
}
