package com.veyra.browser.ui

import android.app.Application
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.veyra.browser.engine.AutofillScripts
import com.veyra.browser.engine.PageTranslator
import com.veyra.browser.engine.ReaderModeExtractor
import com.veyra.browser.engine.VeyraDownloadManager
import com.veyra.browser.engine.VeyraWebViewPool
import com.veyra.browser.engine.WebViewCallbacks
import com.veyra.browser.rust.AutofillProfile
import com.veyra.browser.rust.BackgroundConfig
import com.veyra.browser.rust.BrowserSettings
import com.veyra.browser.rust.BrowserSnapshot
import com.veyra.browser.rust.BrowserTab
import com.veyra.browser.rust.DownloadItem
import com.veyra.browser.rust.DownloadStatus
import com.veyra.browser.rust.HistoryItem
import com.veyra.browser.rust.PermissionPolicy
import com.veyra.browser.rust.ReaderArticle
import com.veyra.browser.rust.SavedCredential
import com.veyra.browser.rust.SearchEngine
import com.veyra.browser.rust.SitePermission
import com.veyra.browser.rust.VeyraNative
import com.veyra.browser.rust.WeatherData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.encodeToJsonElement
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

enum class ActivePanel {
    NONE, TAB_SWITCHER, BOOKMARKS, HISTORY, DOWNLOADS, PASSWORDS, SETTINGS,
    BACKGROUND_CUSTOMIZER, DEV_TOOLS, SITE_SHIELD
}

data class PendingDownloadPrompt(
    val tabId: String,
    val url: String,
    val fileName: String,
    val userAgent: String,
    val contentDisposition: String?,
    val mimeType: String?
)

data class PendingCredentialPrompt(val origin: String, val username: String, val password: String)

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

    private val app = application
    val webViewPool = VeyraWebViewPool(application, this)
    val downloadManager = VeyraDownloadManager(
        context = application,
        scope = viewModelScope,
        onDownloadStarted = { name, url, mime, sysId ->
            dispatchRust(
                "add_download",
                mapOf(
                    "file_name" to JsonPrimitive(name),
                    "url" to JsonPrimitive(url),
                    "mime_type" to JsonPrimitive(mime),
                    "system_download_id" to JsonPrimitive(sysId)
                )
            )
        },
        onDownloadProgress = { sysId, status, downloaded, total, localUri ->
            dispatchRust(
                "update_download_by_system_id",
                buildMap {
                    put("system_download_id", JsonPrimitive(sysId))
                    put("status", VeyraNative.json.encodeToJsonElement(status))
                    put("downloaded_bytes", JsonPrimitive(downloaded))
                    put("total_bytes", JsonPrimitive(total))
                    if (localUri != null) put("local_uri", JsonPrimitive(localUri))
                }
            )
        }
    )

    private val _snapshot = MutableStateFlow(initRustCore())
    val snapshot: StateFlow<BrowserSnapshot> = _snapshot.asStateFlow()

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

    private val _suggestions = MutableStateFlow<List<String>>(emptyList())
    val suggestions: StateFlow<List<String>> = _suggestions.asStateFlow()

    private val _historySuggestions = MutableStateFlow<List<HistoryItem>>(emptyList())
    val historySuggestions: StateFlow<List<HistoryItem>> = _historySuggestions.asStateFlow()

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
        syncPlatformWithSnapshot(_snapshot.value)
        refreshBackgroundPalette(_snapshot.value.settings.background)
        if (_snapshot.value.settings.widgets.showWeather) {
            refreshWeather(_snapshot.value.settings.widgets.weatherCity)
        }
    }

    private fun initRustCore(): BrowserSnapshot {
        val sysDark = (app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val stateDir = File(app.filesDir, "veyra_rust").apply { mkdirs() }
        return if (VeyraNative.isNativeLoaded) {
            VeyraNative.decodeSnapshot(VeyraNative.initCore(stateDir.absolutePath, sysDark))
        } else {
            BrowserSnapshot()
        }
    }

    @Synchronized
    private fun dispatchRust(type: String, fields: Map<String, kotlinx.serialization.json.JsonElement> = emptyMap()): BrowserSnapshot {
        val next = VeyraNative.dispatch(type, fields)
        _snapshot.value = next
        syncPlatformWithSnapshot(next)
        return next
    }

    private fun syncPlatformWithSnapshot(snap: BrowserSnapshot) {
        webViewPool.updateSettings(snap.settings)
        webViewPool.syncSitePermissions(snap.sitePermissions)
        snap.tabsToDestroy.forEach { tabId ->
            webViewPool.destroyTab(tabId)
            _thumbnails.update { it - tabId }
        }
        snap.toast?.let { msg ->
            _toastMessage.value = msg
        }
    }

    private fun refreshBackgroundPalette(bg: BackgroundConfig) {
        viewModelScope.launch(Dispatchers.IO) {
            val pixels = VeyraNative.sampleBackgroundPixels(app, bg)
            dispatchRust(
                "update_background_pixels",
                mapOf("pixels" to VeyraNative.json.encodeToJsonElement(pixels.toList()))
            )
        }
    }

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
        if (city.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val data = fetchWeather(city)
            if (data != null) _weather.value = data
        }
    }

    fun createNewTab(url: String = "", isPrivate: Boolean = false, inBackground: Boolean = false) {
        dispatchRust(
            "new_tab",
            buildMap {
                if (url.isNotBlank()) put("url", JsonPrimitive(url))
                put("is_private", JsonPrimitive(isPrivate))
                put("in_background", JsonPrimitive(inBackground))
            }
        )
        if (!inBackground) {
            _activePanel.value = ActivePanel.NONE
            _readerArticle.value = null
            _autofillCandidates.value = emptyList()
        }
    }

    fun switchToTab(tabId: String) {
        dispatchRust("switch_tab", mapOf("tab_id" to JsonPrimitive(tabId)))
        _activePanel.value = ActivePanel.NONE
        _readerArticle.value = null
        _autofillCandidates.value = emptyList()
    }

    fun duplicateTab(tabId: String) {
        dispatchRust("duplicate_tab", mapOf("tab_id" to JsonPrimitive(tabId)))
        _activePanel.value = ActivePanel.NONE
    }

    fun closeTab(tabId: String) {
        dispatchRust("close_tab", mapOf("tab_id" to JsonPrimitive(tabId)))
    }

    fun closeAllTabs(privateOnly: Boolean = false) {
        dispatchRust("close_all_tabs", mapOf("private_only" to JsonPrimitive(privateOnly)))
    }

    fun restoreClosedTab(id: String) {
        dispatchRust("restore_closed_tab", mapOf("id" to JsonPrimitive(id)))
        _activePanel.value = ActivePanel.NONE
    }

    fun clearClosedTabs() {
        dispatchRust("clear_closed_tabs")
    }

    fun navigateTo(input: String, tabId: String = _snapshot.value.activeTabId) {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return
        clearSuggestions()
        _readerArticle.value = null
        _autofillCandidates.value = emptyList()

        val updated = dispatchRust(
            "navigate",
            mapOf("tab_id" to JsonPrimitive(tabId), "input" to JsonPrimitive(trimmed))
        )
        val tab = updated.tabs.firstOrNull { it.id == tabId } ?: return
        if (tab.safeBrowsingThreatUrl == null && webViewPool.hasWebView(tabId)) {
            webViewPool.loadUrl(tabId, tab.url)
        }
    }

    fun goHome(tabId: String = _snapshot.value.activeTabId) {
        _readerArticle.value = null
        _autofillCandidates.value = emptyList()
        dispatchRust("go_home", mapOf("tab_id" to JsonPrimitive(tabId)))
    }

    fun goBack(tabId: String = _snapshot.value.activeTabId): Boolean {
        val tab = _snapshot.value.tabs.firstOrNull { it.id == tabId } ?: return false
        if (tab.isReaderModeActive) {
            dispatchTabPatch(tabId, isReaderActive = false)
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

    fun goForward(tabId: String = _snapshot.value.activeTabId) {
        val wv = webViewPool.findWebView(tabId) ?: return
        if (wv.canGoForward()) wv.goForward()
    }

    fun reloadOrStop(tabId: String = _snapshot.value.activeTabId) {
        val tab = _snapshot.value.tabs.firstOrNull { it.id == tabId } ?: return
        if (tab.isStartPage) return
        val wv = webViewPool.findWebView(tabId) ?: return
        if (tab.isLoading) wv.stopLoading() else wv.reload()
    }

    fun toggleDesktopMode(tabId: String = _snapshot.value.activeTabId) {
        val tab = _snapshot.value.tabs.firstOrNull { it.id == tabId } ?: return
        val next = !tab.isDesktopMode
        dispatchTabPatch(tabId, isDesktopMode = next)
        webViewPool.applyDesktopMode(tabId, next)
    }

    fun adjustZoom(deltaPercent: Int, reset: Boolean = false, tabId: String = _snapshot.value.activeTabId) {
        val snap = _snapshot.value
        val tab = snap.tabs.firstOrNull { it.id == tabId } ?: return
        val target = if (reset) snap.settings.defaultZoomPercent else (tab.zoomPercent + deltaPercent).coerceIn(50, 200)
        dispatchTabPatch(tabId, zoomPercent = target)
        webViewPool.applyZoom(tabId, target)
    }

    fun toggleReaderMode(tabId: String = _snapshot.value.activeTabId) {
        val tab = _snapshot.value.tabs.firstOrNull { it.id == tabId } ?: return
        if (tab.isReaderModeActive) {
            dispatchTabPatch(tabId, isReaderActive = false)
            _readerArticle.value = null
            return
        }
        val wv = webViewPool.findWebView(tabId) ?: return
        wv.evaluateJavascript(ReaderModeExtractor.EXTRACT_ARTICLE_JS) { raw ->
            val article = ReaderModeExtractor.parseExtractedJson(raw)
            if (article != null) {
                _readerArticle.value = article
                dispatchTabPatch(tabId, isReaderActive = true)
            } else {
                showToast("Reader view isn't available for this page")
            }
        }
    }

    fun translateCurrentPage(targetLangCode: String, tabId: String = _snapshot.value.activeTabId) {
        val wv = webViewPool.findWebView(tabId) ?: return
        viewModelScope.launch {
            dispatchTabPatch(tabId, isLoading = true)
            val ok = PageTranslator.translateActivePage(wv, targetLangCode)
            dispatchTabPatch(
                tabId,
                isLoading = false,
                isTranslated = ok,
                translatedLanguage = if (ok) targetLangCode else null
            )
            showToast(if (ok) "Page translated" else "Could not translate page")
        }
    }

    fun restoreOriginalLanguage(tabId: String = _snapshot.value.activeTabId) {
        val wv = webViewPool.findWebView(tabId) ?: return
        wv.evaluateJavascript(PageTranslator.RESTORE_ORIGINAL_JS, null)
        dispatchTabPatch(tabId, isTranslated = false, translatedLanguage = null)
    }

    fun toggleBookmarkActive() {
        dispatchRust("toggle_bookmark_active")
    }

    fun addBookmark(title: String, url: String, folder: String) {
        dispatchRust(
            "add_bookmark",
            mapOf("title" to JsonPrimitive(title), "url" to JsonPrimitive(url), "folder" to JsonPrimitive(folder))
        )
    }

    fun deleteBookmark(id: Long) {
        dispatchRust("delete_bookmark", mapOf("id" to JsonPrimitive(id)))
    }

    fun importBookmarksHtml(html: String) {
        dispatchRust("import_bookmarks_html", mapOf("html" to JsonPrimitive(html)))
    }

    fun exportBookmarksHtml(): String = VeyraNative.exportBookmarksHtml()

    fun deleteHistoryItem(id: Long) {
        dispatchRust("delete_history_item", mapOf("id" to JsonPrimitive(id)))
    }

    fun clearHistorySince(sinceMs: Long) {
        dispatchRust("clear_history_since", mapOf("since_ms" to JsonPrimitive(sinceMs)))
    }

    fun addShortcut(title: String, url: String, colorHex: Long) {
        dispatchRust(
            "add_shortcut",
            mapOf("title" to JsonPrimitive(title), "url" to JsonPrimitive(url), "color_hex" to JsonPrimitive(colorHex))
        )
    }

    fun deleteShortcut(id: Long) {
        dispatchRust("delete_shortcut", mapOf("id" to JsonPrimitive(id)))
    }

    fun upsertSitePermission(permission: SitePermission) {
        dispatchRust("upsert_site_permission", mapOf("permission" to VeyraNative.json.encodeToJsonElement(permission)))
    }

    fun deleteSitePermission(origin: String) {
        dispatchRust("delete_site_permission", mapOf("origin" to JsonPrimitive(origin)))
    }

    fun deleteDownload(item: DownloadItem) {
        dispatchRust("delete_download", mapOf("id" to JsonPrimitive(item.id)))
    }

    fun clearDownloads() {
        dispatchRust("clear_downloads")
    }

    fun saveCredential(origin: String, username: String, password: String) {
        dispatchRust(
            "save_credential",
            mapOf("origin" to JsonPrimitive(origin), "username" to JsonPrimitive(username), "password" to JsonPrimitive(password))
        )
    }

    fun deleteCredential(id: String) {
        dispatchRust("delete_credential", mapOf("id" to JsonPrimitive(id)))
    }

    fun saveAutofillProfile(profile: AutofillProfile) {
        dispatchRust("save_autofill_profile", mapOf("profile" to VeyraNative.json.encodeToJsonElement(profile)))
    }

    fun updateSettings(transform: (BrowserSettings) -> BrowserSettings) {
        val prevBg = _snapshot.value.settings.background
        val updated = transform(_snapshot.value.settings)
        dispatchRust("update_settings", mapOf("settings" to VeyraNative.json.encodeToJsonElement(updated)))
        if (updated.background != prevBg) {
            refreshBackgroundPalette(updated.background)
        }
    }

    fun updateBackgroundConfig(transform: (BackgroundConfig) -> BackgroundConfig) {
        updateSettings { it.copy(background = transform(it.background)) }
    }

    fun resetSettings() {
        val snap = dispatchRust("reset_settings")
        refreshBackgroundPalette(snap.settings.background)
    }

    fun addCustomSearchEngine(name: String, template: String) {
        dispatchRust("add_custom_search_engine", mapOf("name" to JsonPrimitive(name), "template" to JsonPrimitive(template)))
    }

    fun deleteCustomSearchEngine(id: String) {
        dispatchRust("delete_custom_search_engine", mapOf("id" to JsonPrimitive(id)))
    }

    fun updateWeatherCity(city: String) {
        updateSettings { it.copy(widgets = it.widgets.copy(weatherCity = city)) }
        refreshWeather(city)
    }

    fun clearSuggestions() {
        suggestionJob?.cancel()
        _suggestions.value = emptyList()
        _historySuggestions.value = emptyList()
    }

    fun updateOmniboxQuery(query: String) {
        suggestionJob?.cancel()
        val s = _snapshot.value.settings
        if (query.trim().length < 2) {
            _suggestions.value = emptyList()
            _historySuggestions.value = emptyList()
            return
        }
        suggestionJob = viewModelScope.launch(Dispatchers.IO) {
            delay(160)
            val histJson = VeyraNative.searchHistoryJson(query)
            _historySuggestions.value = runCatching {
                VeyraNative.json.decodeFromString<List<HistoryItem>>(histJson)
            }.getOrDefault(emptyList())
            _suggestions.value = if (s.searchSuggestionsEnabled) {
                fetchSuggestions(query, s.activeSearchEngine)
            } else emptyList()
        }
    }

    fun toggleFullscreen() {
        _isFullscreen.value = !_isFullscreen.value
    }

    fun setFindActive(active: Boolean) {
        val wv = webViewPool.findWebView(_snapshot.value.activeTabId)
        if (!active) {
            wv?.clearMatches()
            _findState.value = FindInPageState()
        } else {
            _findState.update { it.copy(active = true) }
        }
    }

    fun updateFindQuery(query: String) {
        val wv = webViewPool.findWebView(_snapshot.value.activeTabId)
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
        webViewPool.findWebView(_snapshot.value.activeTabId)?.findNext(forward)
    }

    fun evaluateDevToolsJs(script: String, onResult: (String) -> Unit) {
        val wv = webViewPool.findWebView(_snapshot.value.activeTabId)
        if (wv == null) {
            onResult("No active web page")
            return
        }
        onConsoleLog("LOG", "> $script", "DevTools REPL", 0)
        wv.evaluateJavascript(script) { raw ->
            val clean = VeyraWebViewPool.unquoteJsString(raw)
            onConsoleLog("LOG", "< $clean", "DevTools REPL", 0)
            onResult(clean)
        }
    }

    fun clearConsoleLogs() { dispatchRust("clear_console") }
    fun clearNetworkLogs() { dispatchRust("clear_network") }

    fun confirmPendingDownload(allow: Boolean) {
        val pending = _pendingDownload.value ?: return
        _pendingDownload.value = null
        if (!allow) return
        val tab = _snapshot.value.tabs.firstOrNull { it.id == pending.tabId }
        downloadManager.enqueueDownload(
            pending.url, pending.userAgent, pending.contentDisposition, pending.mimeType, tab?.isPrivate == true
        )
        showToast("Downloading ${pending.fileName}")
    }

    fun confirmSaveCredential(save: Boolean) {
        val pending = _pendingCredential.value ?: return
        _pendingCredential.value = null
        if (save) saveCredential(pending.origin, pending.username, pending.password)
    }

    fun applyAutofillCredential(credential: SavedCredential) {
        val wv = webViewPool.findWebView(_snapshot.value.activeTabId) ?: return
        AutofillScripts.fillCredential(wv, credential)
        _autofillCandidates.value = emptyList()
    }

    fun applyAutofillProfile() {
        val wv = webViewPool.findWebView(_snapshot.value.activeTabId) ?: return
        AutofillScripts.fillProfile(wv, _snapshot.value.autofillProfile)
        _autofillCandidates.value = emptyList()
    }

    fun dismissAutofillBar() { _autofillCandidates.value = emptyList() }

    fun resolvePermissionPrompt(allow: Boolean, remember: Boolean) {
        val prompt = _pendingPermission.value ?: return
        _pendingPermission.value = null
        prompt.onDecision(allow, remember)
        if (remember) {
            val host = VeyraNative.extractHost(prompt.origin)
            if (host.isNotBlank()) {
                val existing = _snapshot.value.sitePermissions.firstOrNull { it.origin == host }
                    ?: SitePermission(origin = host)
                val policy = if (allow) PermissionPolicy.ALLOW else PermissionPolicy.BLOCK
                val updated = when {
                    prompt.permissionType.contains("Location", true) -> existing.copy(locationPolicy = policy)
                    prompt.permissionType.contains("Camera", true) -> existing.copy(cameraPolicy = policy)
                    prompt.permissionType.contains("Microphone", true) -> existing.copy(micPolicy = policy)
                    else -> existing
                }
                upsertSitePermission(updated)
            }
        }
    }

    fun proceedPastSafeBrowsingWarning(tabId: String = _snapshot.value.activeTabId) {
        val tab = _snapshot.value.tabs.firstOrNull { it.id == tabId } ?: return
        val threatUrl = tab.safeBrowsingThreatUrl ?: return
        dispatchTabPatch(tabId, clearThreat = true, url = threatUrl)
        webViewPool.loadUrl(tabId, threatUrl)
    }

    fun allowBlockedPopupOnce(tabId: String = _snapshot.value.activeTabId) {
        val tab = _snapshot.value.tabs.firstOrNull { it.id == tabId } ?: return
        val url = tab.lastBlockedPopupUrl
        dispatchTabPatch(tabId, clearPopupBanner = true)
        if (!url.isNullOrBlank()) createNewTab(url = url, isPrivate = tab.isPrivate, inBackground = false)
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
                updateBackgroundConfig { bg ->
                    if (isVideo) {
                        bg.copy(type = com.veyra.browser.rust.BackgroundType.VIDEO, customVideoPath = dest.absolutePath)
                    } else {
                        bg.copy(type = com.veyra.browser.rust.BackgroundType.CUSTOM_IMAGE, customImagePath = dest.absolutePath)
                    }
                }
                showToast(if (isVideo) "Video background applied" else "Custom wallpaper applied")
            }
        }
    }

    fun clearAllBrowsingData(clearHistory: Boolean, clearCookies: Boolean, clearCache: Boolean, clearDownloads: Boolean) {
        viewModelScope.launch {
            if (clearHistory) clearHistorySince(0L)
            if (clearDownloads) clearDownloads()
            if (clearCache || clearCookies) {
                withContext(Dispatchers.Main) { webViewPool.clearBrowsingCache(clearCookies) }
            }
            showToast("Browsing data cleared")
        }
    }

    fun handleFileChooserResult(uris: Array<Uri>?) {
        fileChooserCallback?.onReceiveValue(uris)
        fileChooserCallback = null
    }

    fun onAppBackgroundedOrExiting() {
        dispatchRust("app_backgrounded")
        if (_snapshot.value.settings.clearCookiesOnExit) {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
    }

    fun onTrimMemoryLevel() {
        webViewPool.trimMemory(_snapshot.value.activeTabId)
    }

    private fun dispatchTabPatch(
        tabId: String,
        url: String? = null,
        title: String? = null,
        isLoading: Boolean? = null,
        progress: Int? = null,
        canGoBack: Boolean? = null,
        canGoForward: Boolean? = null,
        isReaderAvailable: Boolean? = null,
        isReaderActive: Boolean? = null,
        isDesktopMode: Boolean? = null,
        zoomPercent: Int? = null,
        safeBrowsingThreatUrl: String? = null,
        clearThreat: Boolean = false,
        blockedPopupUrl: String? = null,
        clearPopupBanner: Boolean = false,
        isTranslated: Boolean? = null,
        translatedLanguage: String? = null
    ) {
        dispatchRust(
            "update_tab_state",
            buildMap {
                put("tab_id", JsonPrimitive(tabId))
                if (url != null) put("url", JsonPrimitive(url))
                if (title != null) put("title", JsonPrimitive(title))
                if (isLoading != null) put("is_loading", JsonPrimitive(isLoading))
                if (progress != null) put("progress", JsonPrimitive(progress))
                if (canGoBack != null) put("can_go_back", JsonPrimitive(canGoBack))
                if (canGoForward != null) put("can_go_forward", JsonPrimitive(canGoForward))
                if (isReaderAvailable != null) put("is_reader_available", JsonPrimitive(isReaderAvailable))
                if (isReaderActive != null) put("is_reader_active", JsonPrimitive(isReaderActive))
                if (isDesktopMode != null) put("is_desktop_mode", JsonPrimitive(isDesktopMode))
                if (zoomPercent != null) put("zoom_percent", JsonPrimitive(zoomPercent))
                if (safeBrowsingThreatUrl != null) put("safe_browsing_threat_url", JsonPrimitive(safeBrowsingThreatUrl))
                put("clear_threat", JsonPrimitive(clearThreat))
                if (blockedPopupUrl != null) put("blocked_popup_url", JsonPrimitive(blockedPopupUrl))
                put("clear_popup_banner", JsonPrimitive(clearPopupBanner))
                if (isTranslated != null) put("is_translated", JsonPrimitive(isTranslated))
                if (translatedLanguage != null) put("translated_language", JsonPrimitive(translatedLanguage))
            }
        )
    }

    // --- WebViewCallbacks ---
    override fun onPageStateChanged(
        tabId: String, url: String?, title: String?, isLoading: Boolean?, progress: Int?,
        canGoBack: Boolean?, canGoForward: Boolean?, isReaderAvailable: Boolean?,
        safeBrowsingThreatUrl: String?, blockedPopupUrl: String?
    ) {
        dispatchTabPatch(
            tabId = tabId, url = url, title = title, isLoading = isLoading, progress = progress,
            canGoBack = canGoBack, canGoForward = canGoForward, isReaderAvailable = isReaderAvailable,
            safeBrowsingThreatUrl = safeBrowsingThreatUrl, blockedPopupUrl = blockedPopupUrl
        )
    }

    override fun onPageVisited(title: String, url: String) {
        dispatchRust("record_visit", mapOf("title" to JsonPrimitive(title), "url" to JsonPrimitive(url)))
    }

    override fun onBlockedResource(tabId: String, category: Int) {
        dispatchRust("record_blocked", mapOf("tab_id" to JsonPrimitive(tabId), "category" to JsonPrimitive(category)))
    }

    override fun onNetworkLog(url: String, method: String, resourceType: String, blocked: Boolean) {
        dispatchRust(
            "log_network",
            mapOf(
                "url" to JsonPrimitive(url),
                "method" to JsonPrimitive(method),
                "resource_type" to JsonPrimitive(resourceType),
                "blocked" to JsonPrimitive(blocked)
            )
        )
    }

    override fun onConsoleLog(level: String, message: String, source: String, line: Int) {
        dispatchRust(
            "log_console",
            mapOf(
                "level" to JsonPrimitive(level),
                "message" to JsonPrimitive(message),
                "source" to JsonPrimitive(source),
                "line" to JsonPrimitive(line)
            )
        )
    }

    override fun onOpenNewTab(url: String, isPrivate: Boolean, inBackground: Boolean) {
        viewModelScope.launch(Dispatchers.Main) { createNewTab(url, isPrivate, inBackground) }
    }

    override fun onDownloadRequested(
        tabId: String, url: String, userAgent: String, contentDisposition: String?, mimeType: String?
    ) {
        val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
        if (_snapshot.value.settings.askBeforeDangerousDownloads && VeyraNative.isDangerousFileName(fileName)) {
            _pendingDownload.value = PendingDownloadPrompt(tabId, url, fileName, userAgent, contentDisposition, mimeType)
            return
        }
        val tab = _snapshot.value.tabs.firstOrNull { it.id == tabId }
        downloadManager.enqueueDownload(url, userAgent, contentDisposition, mimeType, tab?.isPrivate == true)
        showToast("Downloading $fileName")
    }

    override fun onShowFileChooser(callback: ValueCallback<Array<Uri>>, params: WebChromeClient.FileChooserParams): Boolean {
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

    override fun onSitePermissionPrompt(origin: String, permissionType: String, onDecision: (Boolean, Boolean) -> Unit) {
        _pendingPermission.value = PendingSitePermissionPrompt(origin, permissionType, onDecision)
    }

    override fun onCredentialCaptured(origin: String, username: String, password: String) {
        val existing = _snapshot.value.credentials
        if (existing.any { it.username == username && it.password == password }) return
        _pendingCredential.value = PendingCredentialPrompt(origin, username, password)
    }

    override fun onLoginFieldFocused(origin: String) {
        val jsonStr = VeyraNative.findCredentialsJson(origin)
        val matches = runCatching { VeyraNative.json.decodeFromString<List<SavedCredential>>(jsonStr) }.getOrDefault(emptyList())
        if (matches.isNotEmpty() || _snapshot.value.autofillProfile.email.isNotBlank()) {
            _autofillCandidates.value = matches
        }
    }

    override fun onEnterCustomFullscreen(view: View, callback: WebChromeClient.CustomViewCallback) {
        _customVideoView.value = view to callback
    }

    override fun onExitCustomFullscreen() { _customVideoView.value = null }

    override fun onThumbnailCaptured(tabId: String, bitmap: Bitmap) {
        _thumbnails.update { it + (tabId to bitmap) }
    }

    override fun onCleared() {
        webViewPool.destroyAll()
        super.onCleared()
    }

    private fun fetchSuggestions(query: String, engine: SearchEngine): List<String> {
        val template = engine.suggestUrlTemplate ?: return emptyList()
        return runCatching {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val conn = (URL(template.replace("%s", encoded)).openConnection() as HttpURLConnection).apply {
                connectTimeout = 2500
                readTimeout = 2500
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }.trim()
            conn.disconnect()
            if (body.startsWith("[")) {
                val root = JSONArray(body)
                if (root.length() >= 2 && root.optJSONArray(1) != null) {
                    val arr = root.getJSONArray(1)
                    (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }.take(6)
                } else {
                    (0 until root.length()).mapNotNull { root.optJSONObject(it)?.optString("phrase")?.takeIf { p -> p.isNotBlank() } }.take(6)
                }
            } else emptyList()
        }.getOrDefault(emptyList())
    }

    private fun fetchWeather(city: String): WeatherData? {
        return runCatching {
            val encoded = URLEncoder.encode(city.trim(), "UTF-8")
            val geoConn = (URL("https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json").openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000; readTimeout = 5000
            }
            val geoJson = geoConn.inputStream.bufferedReader().use { it.readText() }
            geoConn.disconnect()
            val results = JSONObject(geoJson).optJSONArray("results") ?: return null
            if (results.length() == 0) return null
            val first = results.getJSONObject(0)
            val lat = first.getDouble("latitude")
            val lon = first.getDouble("longitude")
            val resolvedName = first.optString("name", city)
            val wConn = (URL("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code&timezone=auto").openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000; readTimeout = 5000
            }
            val wJson = wConn.inputStream.bufferedReader().use { it.readText() }
            wConn.disconnect()
            val current = JSONObject(wJson).getJSONObject("current")
            val code = current.optInt("weather_code", 0)
            val (cond, sym) = when (code) {
                0 -> "Clear" to "☀"
                1, 2 -> "Partly Cloudy" to "⛅"
                3 -> "Overcast" to "☁"
                45, 48 -> "Fog" to "🌫"
                51, 53, 55, 61, 63, 65, 80, 81, 82 -> "Rain" to "🌧"
                71, 73, 75, 77, 85, 86 -> "Snow" to "❄"
                95, 96, 99 -> "Storm" to "⚡"
                else -> "Fair" to "✦"
            }
            WeatherData(resolvedName, current.getDouble("temperature_2m"), cond, sym, System.currentTimeMillis())
        }.getOrNull()
    }
}
