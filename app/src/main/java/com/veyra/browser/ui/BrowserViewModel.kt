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
import com.veyra.browser.engine.FaviconCacheManager
import com.veyra.browser.engine.PageTranslator
import com.veyra.browser.engine.ReaderModeExtractor
import com.veyra.browser.engine.VeyraDownloadManager
import com.veyra.browser.engine.VeyraWebViewPool
import com.veyra.browser.engine.WebViewCallbacks
import com.veyra.browser.rust.AutofillProfile
import com.veyra.browser.rust.BackgroundConfig
import com.veyra.browser.rust.BrowserSettings
import com.veyra.browser.rust.BrowserSnapshot
import com.veyra.browser.rust.DownloadItem
import com.veyra.browser.rust.DownloadStatus
import com.veyra.browser.rust.HistoryItem
import com.veyra.browser.rust.PermissionPolicy
import com.veyra.browser.rust.QrMatrix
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
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.encodeToJsonElement
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.zip.ZipInputStream

enum class ActivePanel {
    NONE,
    TAB_SWITCHER,
    BOOKMARKS,
    HISTORY,
    DOWNLOADS,
    PASSWORDS,
    SETTINGS,
    BACKGROUND_CUSTOMIZER,
    THEME_STUDIO,
    EXTENSIONS,
    READING_LIST,
    QUICK_NOTES,
    QR_GENERATOR,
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
    val faviconCache = FaviconCacheManager(application)
    val webViewPool = VeyraWebViewPool(application, this)
    val downloadManager = VeyraDownloadManager(
        context = application,
        scope = viewModelScope,
        onDownloadAdded = { id, name, url, mime, localPath ->
            dispatchRust(
                "add_download",
                mapOf(
                    "id_override" to JsonPrimitive(id),
                    "file_name" to JsonPrimitive(name),
                    "url" to JsonPrimitive(url),
                    "mime_type" to JsonPrimitive(mime),
                    "local_path" to JsonPrimitive(localPath)
                )
            )
        },
        onDownloadProgress = { id, status, downloaded, total, speedBps, etaSeconds, localPath, localUri ->
            dispatchRust(
                "update_download_progress",
                buildMap {
                    put("id", JsonPrimitive(id))
                    put("status", VeyraNative.json.encodeToJsonElement(status))
                    put("downloaded_bytes", JsonPrimitive(downloaded))
                    put("total_bytes", JsonPrimitive(total))
                    put("speed_bps", JsonPrimitive(speedBps))
                    put("eta_seconds", JsonPrimitive(etaSeconds))
                    if (localPath != null) put("local_path", JsonPrimitive(localPath))
                    if (localUri != null) put("local_uri", JsonPrimitive(localUri))
                }
            )
        }
    )

    private val _snapshot = MutableStateFlow(initRustCore())
    val snapshot: StateFlow<BrowserSnapshot> = _snapshot.asStateFlow()

    private val _thumbnails = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    val thumbnails: StateFlow<Map<String, Bitmap>> = _thumbnails.asStateFlow()

    private val _favicons = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    val favicons: StateFlow<Map<String, Bitmap>> = _favicons.asStateFlow()

    private val _activePanel = MutableStateFlow(ActivePanel.NONE)
    val activePanel: StateFlow<ActivePanel> = _activePanel.asStateFlow()

    private val _sidebarOpen = MutableStateFlow(false)
    val sidebarOpen: StateFlow<Boolean> = _sidebarOpen.asStateFlow()

    private val _isFullscreen = MutableStateFlow(false)
    val isFullscreen: StateFlow<Boolean> = _isFullscreen.asStateFlow()

    private val _isInPipMode = MutableStateFlow(false)
    val isInPipMode: StateFlow<Boolean> = _isInPipMode.asStateFlow()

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
    var onRequestPip: (() -> Unit)? = null
    var onPinWebsiteAppShortcut: ((title: String, url: String) -> Unit)? = null

    init {
        syncPlatformWithSnapshot(_snapshot.value)
        refreshBackgroundPalette(_snapshot.value.settings.background)
        if (_snapshot.value.settings.widgets.showWeather) {
            refreshWeather(_snapshot.value.settings.widgets.weatherCity)
        }
        viewModelScope.launch(Dispatchers.IO) {
            val loaded = buildMap {
                _snapshot.value.faviconCache.take(64).forEach { entry ->
                    faviconCache.getDiskOrMemoryBitmap(entry.host)?.let { put(entry.host, it) }
                }
            }
            if (loaded.isNotEmpty()) {
                _favicons.update { loaded + it }
            }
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
        downloadManager.updateConcurrency(snap.settings.maxConcurrentDownloads)
        snap.tabsToDestroy.forEach { tabId ->
            webViewPool.destroyTab(tabId)
            _thumbnails.update { it - tabId }
        }
        snap.toast?.let { msg -> _toastMessage.value = msg }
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
        if (panel != ActivePanel.NONE) _sidebarOpen.value = false
    }

    fun setSidebarOpen(open: Boolean) { _sidebarOpen.value = open }
    fun toggleSidebar() { _sidebarOpen.value = !_sidebarOpen.value }
    fun setInPipMode(inPip: Boolean) { _isInPipMode.value = inPip }
    fun triggerPip() { onRequestPip?.invoke() }

    fun showToast(message: String) { _toastMessage.value = message }
    fun clearToast() { _toastMessage.value = null }

    fun refreshWeather(city: String) {
        if (city.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val data = fetchWeather(city)
            if (data != null) _weather.value = data
        }
    }

    // --- Tabs, Workspaces, Groups & Split Screen ---
    fun createNewTab(
        url: String = "",
        isPrivate: Boolean = false,
        inBackground: Boolean = false,
        groupId: String? = null,
        isAppMode: Boolean = false
    ) {
        dispatchRust(
            "new_tab",
            buildMap {
                if (url.isNotBlank()) put("url", JsonPrimitive(url))
                put("is_private", JsonPrimitive(isPrivate))
                put("in_background", JsonPrimitive(inBackground))
                if (groupId != null) put("group_id", JsonPrimitive(groupId))
                put("is_app_mode", JsonPrimitive(isAppMode))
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

    fun reorderTab(fromTabId: String, toTabId: String) {
        dispatchRust("reorder_tab", mapOf("from_tab_id" to JsonPrimitive(fromTabId), "to_tab_id" to JsonPrimitive(toTabId)))
    }

    fun togglePinTab(tabId: String) {
        dispatchRust("toggle_pin_tab", mapOf("tab_id" to JsonPrimitive(tabId)))
    }

    fun sleepTab(tabId: String) {
        dispatchRust("sleep_tab", mapOf("tab_id" to JsonPrimitive(tabId)))
    }

    fun closeTab(tabId: String) { dispatchRust("close_tab", mapOf("tab_id" to JsonPrimitive(tabId))) }
    fun closeAllTabs(privateOnly: Boolean = false) { dispatchRust("close_all_tabs", mapOf("private_only" to JsonPrimitive(privateOnly))) }
    fun restoreClosedTab(id: String) { dispatchRust("restore_closed_tab", mapOf("id" to JsonPrimitive(id))); _activePanel.value = ActivePanel.NONE }
    fun clearClosedTabs() { dispatchRust("clear_closed_tabs") }
    fun restoreLastSession() { dispatchRust("restore_last_session") }

    fun switchWorkspace(workspaceId: String) { dispatchRust("switch_workspace", mapOf("workspace_id" to JsonPrimitive(workspaceId))) }
    fun createWorkspace(name: String, iconName: String, colorArgb: Long) {
        dispatchRust("create_workspace", mapOf("name" to JsonPrimitive(name), "icon_name" to JsonPrimitive(iconName), "color_argb" to JsonPrimitive(colorArgb)))
    }
    fun deleteWorkspace(workspaceId: String) { dispatchRust("delete_workspace", mapOf("workspace_id" to JsonPrimitive(workspaceId))) }

    fun createTabGroup(name: String, category: String, colorArgb: Long) {
        dispatchRust("create_tab_group", mapOf("name" to JsonPrimitive(name), "category" to JsonPrimitive(category), "color_argb" to JsonPrimitive(colorArgb)))
    }
    fun assignTabToGroup(tabId: String, groupId: String?) {
        dispatchRust("assign_tab_to_group", mapOf("tab_id" to JsonPrimitive(tabId), "group_id" to if (groupId == null) JsonNull else JsonPrimitive(groupId)))
    }
    fun toggleTabGroupCollapsed(groupId: String) { dispatchRust("toggle_tab_group_collapsed", mapOf("group_id" to JsonPrimitive(groupId))) }
    fun setTabGroupColor(groupId: String, colorArgb: Long) {
        dispatchRust("set_tab_group_color", mapOf("group_id" to JsonPrimitive(groupId), "color_argb" to JsonPrimitive(colorArgb)))
    }
    fun deleteTabGroup(groupId: String) { dispatchRust("delete_tab_group", mapOf("group_id" to JsonPrimitive(groupId))) }

    fun enableSplitScreen(secondaryTabId: String? = null, secondaryUrl: String? = null) {
        dispatchRust(
            "enable_split_screen",
            buildMap {
                if (secondaryTabId != null) put("secondary_tab_id", JsonPrimitive(secondaryTabId))
                if (secondaryUrl != null) put("secondary_url", JsonPrimitive(secondaryUrl))
            }
        )
        _sidebarOpen.value = false
    }
    fun disableSplitScreen() { dispatchRust("disable_split_screen") }
    fun swapSplitScreenPanes() { dispatchRust("swap_split_screen_panes") }
    fun setSplitRatio(ratio: Float) { dispatchRust("set_split_ratio", mapOf("ratio" to JsonPrimitive(ratio))) }
    fun setFocusedSplitPane(pane: Int) { dispatchRust("set_focused_split_pane", mapOf("pane" to JsonPrimitive(pane))) }

    // --- Extensions Ecosystem ---
    fun installExtension(id: String) { dispatchRust("install_extension", mapOf("id" to JsonPrimitive(id))) }
    fun toggleExtension(id: String) { dispatchRust("toggle_extension", mapOf("id" to JsonPrimitive(id))) }
    fun uninstallExtension(id: String) { dispatchRust("uninstall_extension", mapOf("id" to JsonPrimitive(id))) }
    fun updateExtension(id: String) { dispatchRust("update_extension", mapOf("id" to JsonPrimitive(id))) }
    fun updateAllExtensions() { dispatchRust("update_all_extensions") }
    fun setExtensionHosts(id: String, hostPattern: String, allowedHosts: List<String>) {
        dispatchRust(
            "set_extension_hosts",
            mapOf(
                "id" to JsonPrimitive(id),
                "host_pattern" to JsonPrimitive(hostPattern),
                "allowed_hosts" to VeyraNative.json.encodeToJsonElement(allowedHosts)
            )
        )
    }
    fun applyExtensionProfile(id: String) { dispatchRust("apply_extension_profile", mapOf("id" to JsonPrimitive(id))) }
    fun createExtensionProfile(name: String, description: String = "") {
        dispatchRust("create_extension_profile", mapOf("name" to JsonPrimitive(name), "description" to JsonPrimitive(description)))
    }
    fun deleteExtensionProfile(id: String) { dispatchRust("delete_extension_profile", mapOf("id" to JsonPrimitive(id))) }
    fun clearExtensionLogs() { dispatchRust("clear_extension_logs") }
    fun exportExtensionsJson(): String = VeyraNative.exportExtensionsJson()
    fun importExtensionsJson(json: String) {
        dispatchRust("import_extensions_json", mapOf("json" to JsonPrimitive(json)))
    }
    fun addCustomExtension(
        name: String,
        desc: String,
        host: String,
        js: String,
        css: String,
        category: String = "Developer Tools"
    ) {
        dispatchRust(
            "add_custom_extension",
            mapOf(
                "name" to JsonPrimitive(name),
                "description" to JsonPrimitive(desc),
                "category" to JsonPrimitive(category),
                "host_pattern" to JsonPrimitive(host),
                "content_js" to JsonPrimitive(js),
                "content_css" to JsonPrimitive(css)
            )
        )
    }

    fun parseAndInstallExtensionZip(uri: Uri, onResult: (ok: Boolean, message: String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val outcome = runCatching {
                var manifestName = ""
                var manifestDesc = ""
                var manifestHost = "*"
                val jsBuf = StringBuilder()
                val cssBuf = StringBuilder()
                app.contentResolver.openInputStream(uri)?.use { stream ->
                    ZipInputStream(stream).use { zis ->
                        var entry = zis.nextEntry
                        var entriesRead = 0
                        while (entry != null && entriesRead < 40) {
                            entriesRead++
                            if (!entry.isDirectory && !entry.name.contains("..")) {
                                val text = zis.readBytes().take(65_536).toByteArray().decodeToString()
                                val lower = entry.name.lowercase()
                                when {
                                    lower.endsWith("manifest.json") -> {
                                        runCatching {
                                            val obj = JSONObject(text)
                                            manifestName = obj.optString("name", manifestName)
                                            manifestDesc = obj.optString("description", manifestDesc)
                                            val cs = obj.optJSONArray("content_scripts")?.optJSONObject(0)
                                            val matches = cs?.optJSONArray("matches")?.optString(0)
                                            if (!matches.isNullOrBlank()) manifestHost = matches
                                        }
                                    }
                                    lower.endsWith(".js") -> jsBuf.appendLine(text)
                                    lower.endsWith(".css") -> cssBuf.appendLine(text)
                                }
                            }
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                }
                val finalName = manifestName.ifBlank { "ZIP Extension" }
                val jsStr = jsBuf.toString().trim()
                val cssStr = cssBuf.toString().trim()
                if (jsStr.isEmpty() && cssStr.isEmpty()) {
                    false to "ZIP archive contains no .js or .css content scripts"
                } else {
                    withContext(Dispatchers.Main) {
                        addCustomExtension(
                            name = finalName,
                            desc = manifestDesc.ifBlank { "Imported from extension ZIP package" },
                            host = manifestHost,
                            js = jsStr,
                            css = cssStr,
                            category = "Developer Tools"
                        )
                    }
                    true to "Installed \"$finalName\" from ZIP"
                }
            }.getOrElse { err -> false to "ZIP import failed: ${err.message}" }
            withContext(Dispatchers.Main) { onResult(outcome.first, outcome.second) }
        }
    }

    // --- Liquid Glass & Favicons ---
    fun toggleLiquidGlass() {
        val next = !_snapshot.value.settings.liquidGlassEnabled
        updateSettings { it.copy(liquidGlassEnabled = next) }
        showToast(if (next) "Liquid Glass enabled" else "Liquid Glass disabled (Solid UI)")
    }

    fun clearFaviconCache() {
        val customPaths = _snapshot.value.faviconCache
            .filter { it.isCustom }
            .mapNotNull { it.localPath }
            .toSet()
        faviconCache.clearDiskAndMemory(customPaths)
        _favicons.value = emptyMap()
        dispatchRust("clear_favicon_cache")
    }

    fun refreshAllFavicons() {
        dispatchRust("refresh_all_favicons")
        val snap = _snapshot.value
        val urlsToFetch = (snap.shortcuts.map { it.url } + snap.bookmarks.map { it.url }).distinct().take(24)
        viewModelScope.launch(Dispatchers.IO) {
            urlsToFetch.forEach { url ->
                val host = VeyraNative.extractHost(url)
                if (host.isNotBlank()) {
                    val scheme = if (url.startsWith("http://")) "http" else "https"
                    val iconUrl = "$scheme://$host/favicon.ico"
                    val localPath = faviconCache.fetchAndCacheIcon(host, iconUrl, null, 0)
                    if (localPath != null) {
                        val bmp = faviconCache.getDiskOrMemoryBitmap(host)
                        withContext(Dispatchers.Main) {
                            if (bmp != null) _favicons.update { it + (host to bmp) }
                            dispatchRust(
                                "upsert_favicon_entry",
                                mapOf(
                                    "host" to JsonPrimitive(host),
                                    "icon_url" to JsonPrimitive(iconUrl),
                                    "local_path" to JsonPrimitive(localPath),
                                    "is_custom" to JsonPrimitive(false)
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    fun importCustomSearchEngineIcon(engineId: String, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val bytes = runCatching {
                app.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull() ?: return@launch
            val savedPath = faviconCache.saveCustomIconFromStream(engineId, bytes) ?: return@launch
            withContext(Dispatchers.Main) {
                dispatchRust(
                    "set_custom_engine_icon",
                    mapOf(
                        "id" to JsonPrimitive(engineId),
                        "icon_url" to JsonNull,
                        "custom_icon_uri" to JsonPrimitive(savedPath)
                    )
                )
            }
        }
    }

    fun autoFetchSearchEngineIcon(engine: SearchEngine) {
        val host = VeyraNative.extractHost(engine.searchUrlTemplate)
        if (host.isBlank()) return
        val scheme = if (engine.searchUrlTemplate.startsWith("http://")) "http" else "https"
        val candidate = "$scheme://$host/favicon.ico"
        viewModelScope.launch(Dispatchers.IO) {
            val local = faviconCache.fetchAndCacheIcon("engine_${engine.id}", candidate, null, 0)
            withContext(Dispatchers.Main) {
                dispatchRust(
                    "set_custom_engine_icon",
                    mapOf(
                        "id" to JsonPrimitive(engine.id),
                        "icon_url" to JsonPrimitive(candidate),
                        "custom_icon_uri" to (local?.let { JsonPrimitive(it) } ?: JsonNull)
                    )
                )
            }
        }
    }

    fun resetCustomSearchEngineIcon(engineId: String) {
        dispatchRust("reset_custom_engine_icon", mapOf("id" to JsonPrimitive(engineId)))
    }

    // --- Theme Studio ---
    fun applyThemePreset(id: String) { dispatchRust("apply_custom_theme_preset", mapOf("id" to JsonPrimitive(id))) }
    fun saveCustomThemePreset(
        name: String, primary: Long, secondary: Long, surface: Long,
        intensity: Float, refraction: Float, radiusDp: Float, isDark: Boolean
    ) {
        dispatchRust(
            "save_custom_theme_preset",
            mapOf(
                "name" to JsonPrimitive(name),
                "primary_argb" to JsonPrimitive(primary),
                "secondary_argb" to JsonPrimitive(secondary),
                "surface_argb" to JsonPrimitive(surface),
                "glass_intensity" to JsonPrimitive(intensity),
                "glass_refraction" to JsonPrimitive(refraction),
                "corner_radius_dp" to JsonPrimitive(radiusDp),
                "is_dark" to JsonPrimitive(isDark)
            )
        )
    }
    fun deleteCustomThemePreset(id: String) { dispatchRust("delete_custom_theme_preset", mapOf("id" to JsonPrimitive(id))) }

    // --- Reading List, Quick Notes, QR, App Mode ---
    fun addActiveToReadingList() {
        val tab = _snapshot.value.focusedTab
        if (tab.isStartPage || tab.url.isBlank()) return
        dispatchRust(
            "add_to_reading_list",
            buildMap {
                put("title", JsonPrimitive(tab.title))
                put("url", JsonPrimitive(tab.url))
                put("favicon_url", tab.faviconUrl?.let { JsonPrimitive(it) } ?: JsonNull)
                put("excerpt", JsonPrimitive(VeyraNative.formatDisplayHost(tab.url)))
            }
        )
    }

    // --- Command Center Customization ---
    fun setCommandCategory(category: String) {
        dispatchRust("set_command_category", mapOf("category" to JsonPrimitive(category)))
    }
    fun toggleCommandPinned(id: String) {
        dispatchRust("toggle_command_pinned", mapOf("id" to JsonPrimitive(id)))
    }
    fun toggleCommandVisible(id: String) {
        dispatchRust("toggle_command_visible", mapOf("id" to JsonPrimitive(id)))
    }
    fun reorderCommandAction(fromId: String, toId: String) {
        dispatchRust("reorder_command_action", mapOf("from_id" to JsonPrimitive(fromId), "to_id" to JsonPrimitive(toId)))
    }
    fun addCustomCommandShortcut(
        label: String, category: String, actionType: String, payload: String, iconKey: String, pinned: Boolean
    ) {
        dispatchRust(
            "add_custom_command_shortcut",
            mapOf(
                "label" to JsonPrimitive(label),
                "category" to JsonPrimitive(category),
                "action_type" to JsonPrimitive(actionType),
                "payload" to JsonPrimitive(payload),
                "icon_key" to JsonPrimitive(iconKey),
                "pinned" to JsonPrimitive(pinned)
            )
        )
    }
    fun deleteCustomCommandShortcut(id: String) {
        dispatchRust("delete_custom_command_shortcut", mapOf("id" to JsonPrimitive(id)))
    }
    fun resetCommandCenter() { dispatchRust("reset_command_center") }
    fun toggleDarkReaderExtension() {
        val dr = _snapshot.value.extensions.firstOrNull { it.id == "ext_dark_reader" }
        if (dr != null) {
            if (!dr.installed) installExtension(dr.id) else toggleExtension(dr.id)
            webViewPool.findWebView(_snapshot.value.focusedTab.id)?.let { wv ->
                if (!dr.enabled) {
                    val script = VeyraNative.getExtensionScriptForUrl(_snapshot.value.focusedTab.url)
                    if (script.isNotBlank()) wv.evaluateJavascript(script, null)
                } else {
                    wv.reload()
                }
            }
            showToast(if (!dr.enabled) "Dark Reader enabled" else "Dark Reader disabled")
        }
    }
    fun runCustomCommandShortcut(shortcut: com.veyra.browser.rust.CustomCommandShortcut) {
        when (shortcut.actionType) {
            "open_url" -> navigateTo(shortcut.payload)
            "search_query" -> navigateTo(shortcut.payload)
            "run_js" -> {
                val tab = _snapshot.value.focusedTab
                val wv = webViewPool.findWebView(tab.id)
                if (wv == null || tab.isStartPage) {
                    showToast("Open a website to run page script")
                } else {
                    wv.evaluateJavascript(shortcut.payload, null)
                    showToast("Ran ${shortcut.label}")
                }
            }
            else -> navigateTo(shortcut.payload)
        }
    }
    fun toggleReadingListRead(id: Long) { dispatchRust("toggle_reading_list_read", mapOf("id" to JsonPrimitive(id))) }
    fun deleteReadingListItem(id: Long) { dispatchRust("delete_reading_list_item", mapOf("id" to JsonPrimitive(id))) }

    fun upsertQuickNote(id: Long?, title: String, content: String, attachedUrl: String?, pinned: Boolean) {
        dispatchRust(
            "upsert_quick_note",
            buildMap {
                put("id", if (id == null) JsonNull else JsonPrimitive(id))
                put("title", JsonPrimitive(title))
                put("content", JsonPrimitive(content))
                put("attached_url", if (attachedUrl == null) JsonNull else JsonPrimitive(attachedUrl))
                put("pinned", JsonPrimitive(pinned))
            }
        )
    }
    fun deleteQuickNote(id: Long) { dispatchRust("delete_quick_note", mapOf("id" to JsonPrimitive(id))) }

    fun generateQr(content: String): QrMatrix? = VeyraNative.generateQr(content)

    fun toggleAppMode(tabId: String = _snapshot.value.focusedTab.id) {
        val tab = _snapshot.value.tabs.firstOrNull { it.id == tabId } ?: return
        val next = !tab.isAppMode
        dispatchTabPatch(tabId, isAppMode = next)
        showToast(if (next) "Website App Mode enabled" else "Exited App Mode")
    }

    fun installWebsiteAsAppShortcut() {
        val tab = _snapshot.value.focusedTab
        if (tab.isStartPage || tab.url.isBlank()) return
        onPinWebsiteAppShortcut?.invoke(tab.title, tab.url)
    }

    // --- Navigation ---
    fun navigateTo(input: String, tabId: String = _snapshot.value.focusedTab.id) {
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

    fun goHome(tabId: String = _snapshot.value.focusedTab.id) {
        _readerArticle.value = null
        _autofillCandidates.value = emptyList()
        dispatchRust("go_home", mapOf("tab_id" to JsonPrimitive(tabId)))
    }

    fun goBack(tabId: String = _snapshot.value.focusedTab.id): Boolean {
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

    fun goForward(tabId: String = _snapshot.value.focusedTab.id) {
        val wv = webViewPool.findWebView(tabId) ?: return
        if (wv.canGoForward()) wv.goForward()
    }

    fun reloadOrStop(tabId: String = _snapshot.value.focusedTab.id) {
        val tab = _snapshot.value.tabs.firstOrNull { it.id == tabId } ?: return
        if (tab.isStartPage) return
        val wv = webViewPool.findWebView(tabId) ?: return
        if (tab.isLoading) wv.stopLoading() else wv.reload()
    }

    fun toggleDesktopMode(tabId: String = _snapshot.value.focusedTab.id) {
        val tab = _snapshot.value.tabs.firstOrNull { it.id == tabId } ?: return
        val next = !tab.isDesktopMode
        dispatchTabPatch(tabId, isDesktopMode = next)
        webViewPool.applyDesktopMode(tabId, next)
        showToast(if (next) "Desktop site enabled" else "Mobile site restored")
    }

    fun adjustZoom(deltaPercent: Int, reset: Boolean = false, tabId: String = _snapshot.value.focusedTab.id) {
        val snap = _snapshot.value
        val tab = snap.tabs.firstOrNull { it.id == tabId } ?: return
        val target = if (reset) snap.settings.defaultZoomPercent else (tab.zoomPercent + deltaPercent).coerceIn(50, 200)
        dispatchTabPatch(tabId, zoomPercent = target)
        webViewPool.applyZoom(tabId, target)
    }

    fun toggleReaderMode(tabId: String = _snapshot.value.focusedTab.id) {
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

    fun translateCurrentPage(targetLangCode: String, tabId: String = _snapshot.value.focusedTab.id) {
        val wv = webViewPool.findWebView(tabId) ?: return
        viewModelScope.launch {
            dispatchTabPatch(tabId, isLoading = true)
            val ok = PageTranslator.translateActivePage(wv, targetLangCode)
            dispatchTabPatch(tabId, isLoading = false, isTranslated = ok, translatedLanguage = if (ok) targetLangCode else null)
            showToast(if (ok) "Page translated" else "Could not translate page")
        }
    }

    fun restoreOriginalLanguage(tabId: String = _snapshot.value.focusedTab.id) {
        val wv = webViewPool.findWebView(tabId) ?: return
        wv.evaluateJavascript(PageTranslator.RESTORE_ORIGINAL_JS, null)
        dispatchTabPatch(tabId, isTranslated = false, translatedLanguage = null)
    }

    fun toggleBookmarkActive() { dispatchRust("toggle_bookmark_active") }
    fun addBookmark(title: String, url: String, folder: String, faviconUrl: String? = null) {
        dispatchRust(
            "add_bookmark",
            buildMap {
                put("title", JsonPrimitive(title))
                put("url", JsonPrimitive(url))
                put("favicon_url", faviconUrl?.let { JsonPrimitive(it) } ?: JsonNull)
                put("folder", JsonPrimitive(folder))
            }
        )
    }
    fun deleteBookmark(id: Long) { dispatchRust("delete_bookmark", mapOf("id" to JsonPrimitive(id))) }
    fun importBookmarksHtml(html: String) { dispatchRust("import_bookmarks_html", mapOf("html" to JsonPrimitive(html))) }
    fun exportBookmarksHtml(): String = VeyraNative.exportBookmarksHtml()
    fun exportFullBackupJson(): String = VeyraNative.exportFullBackupJson()
    fun importFullBackupJson(json: String) { dispatchRust("import_full_backup_json", mapOf("json" to JsonPrimitive(json))) }

    fun deleteHistoryItem(id: Long) { dispatchRust("delete_history_item", mapOf("id" to JsonPrimitive(id))) }
    fun clearHistorySince(sinceMs: Long) { dispatchRust("clear_history_since", mapOf("since_ms" to JsonPrimitive(sinceMs))) }

    fun addShortcut(title: String, url: String, colorHex: Long) {
        dispatchRust("add_shortcut", mapOf("title" to JsonPrimitive(title), "url" to JsonPrimitive(url), "color_hex" to JsonPrimitive(colorHex)))
    }
    fun deleteShortcut(id: Long) { dispatchRust("delete_shortcut", mapOf("id" to JsonPrimitive(id))) }

    fun upsertSitePermission(permission: SitePermission) {
        dispatchRust("upsert_site_permission", mapOf("permission" to VeyraNative.json.encodeToJsonElement(permission)))
    }
    fun deleteSitePermission(origin: String) { dispatchRust("delete_site_permission", mapOf("origin" to JsonPrimitive(origin))) }

    fun startManualDownload(url: String) {
        val normalized = if (url.contains("://")) url.trim() else "https://${url.trim()}"
        downloadManager.enqueueDownload(normalized)
        showToast("Added to download queue")
    }
    fun deleteDownload(item: DownloadItem) {
        downloadManager.cancelDownload(item)
        dispatchRust("delete_download", mapOf("id" to JsonPrimitive(item.id)))
    }
    fun clearDownloads() { dispatchRust("clear_downloads") }

    fun saveCredential(origin: String, username: String, password: String) {
        dispatchRust("save_credential", mapOf("origin" to JsonPrimitive(origin), "username" to JsonPrimitive(username), "password" to JsonPrimitive(password)))
    }
    fun deleteCredential(id: String) { dispatchRust("delete_credential", mapOf("id" to JsonPrimitive(id))) }
    fun saveAutofillProfile(profile: AutofillProfile) {
        dispatchRust("save_autofill_profile", mapOf("profile" to VeyraNative.json.encodeToJsonElement(profile)))
    }

    fun updateSettings(transform: (BrowserSettings) -> BrowserSettings) {
        val prevBg = _snapshot.value.settings.background
        val updated = transform(_snapshot.value.settings)
        dispatchRust("update_settings", mapOf("settings" to VeyraNative.json.encodeToJsonElement(updated)))
        if (updated.background != prevBg) refreshBackgroundPalette(updated.background)
    }
    fun updateBackgroundConfig(transform: (BackgroundConfig) -> BackgroundConfig) { updateSettings { it.copy(background = transform(it.background)) } }
    fun resetSettings() {
        val snap = dispatchRust("reset_settings")
        refreshBackgroundPalette(snap.settings.background)
    }

    fun addCustomSearchEngine(name: String, template: String) {
        dispatchRust("add_custom_search_engine", mapOf("name" to JsonPrimitive(name), "template" to JsonPrimitive(template)))
    }
    fun deleteCustomSearchEngine(id: String) { dispatchRust("delete_custom_search_engine", mapOf("id" to JsonPrimitive(id))) }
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

    fun toggleFullscreen() { _isFullscreen.value = !_isFullscreen.value }

    fun setFindActive(active: Boolean) {
        val wv = webViewPool.findWebView(_snapshot.value.focusedTab.id)
        if (!active) {
            wv?.clearMatches()
            _findState.value = FindInPageState()
        } else {
            _findState.update { it.copy(active = true) }
        }
    }

    fun updateFindQuery(query: String) {
        val wv = webViewPool.findWebView(_snapshot.value.focusedTab.id)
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

    fun findNext(forward: Boolean) { webViewPool.findWebView(_snapshot.value.focusedTab.id)?.findNext(forward) }

    fun evaluateDevToolsJs(script: String, onResult: (String) -> Unit) {
        val wv = webViewPool.findWebView(_snapshot.value.focusedTab.id)
        if (wv == null) { onResult("No active web page"); return }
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
        downloadManager.enqueueDownload(pending.url, pending.userAgent, pending.contentDisposition, pending.mimeType, tab?.isPrivate == true)
        showToast("Downloading ${pending.fileName}")
    }

    fun confirmSaveCredential(save: Boolean) {
        val pending = _pendingCredential.value ?: return
        _pendingCredential.value = null
        if (save) saveCredential(pending.origin, pending.username, pending.password)
    }

    fun applyAutofillCredential(credential: SavedCredential) {
        val wv = webViewPool.findWebView(_snapshot.value.focusedTab.id) ?: return
        AutofillScripts.fillCredential(wv, credential)
        _autofillCandidates.value = emptyList()
    }

    fun applyAutofillProfile() {
        val wv = webViewPool.findWebView(_snapshot.value.focusedTab.id) ?: return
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
                val existing = _snapshot.value.sitePermissions.firstOrNull { it.origin == host } ?: SitePermission(origin = host)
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

    fun proceedPastSafeBrowsingWarning(tabId: String = _snapshot.value.focusedTab.id) {
        val tab = _snapshot.value.tabs.firstOrNull { it.id == tabId } ?: return
        val threatUrl = tab.safeBrowsingThreatUrl ?: return
        dispatchTabPatch(tabId, clearThreat = true, url = threatUrl)
        webViewPool.loadUrl(tabId, threatUrl)
    }

    fun allowBlockedPopupOnce(tabId: String = _snapshot.value.focusedTab.id) {
        val tab = _snapshot.value.tabs.firstOrNull { it.id == tabId } ?: return
        val url = tab.lastBlockedPopupUrl
        dispatchTabPatch(tabId, clearPopupBanner = true)
        if (!url.isNullOrBlank()) createNewTab(url = url, isPrivate = tab.isPrivate, inBackground = false)
    }

    fun dismissPopupBanner(tabId: String = _snapshot.value.focusedTab.id) {
        dispatchTabPatch(tabId, clearPopupBanner = true)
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
                    if (isVideo) bg.copy(type = com.veyra.browser.rust.BackgroundType.VIDEO, customVideoPath = dest.absolutePath)
                    else bg.copy(type = com.veyra.browser.rust.BackgroundType.CUSTOM_IMAGE, customImagePath = dest.absolutePath)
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
        faviconUrl: String? = null,
        isLoading: Boolean? = null,
        progress: Int? = null,
        canGoBack: Boolean? = null,
        canGoForward: Boolean? = null,
        isReaderAvailable: Boolean? = null,
        isReaderActive: Boolean? = null,
        isDesktopMode: Boolean? = null,
        isAppMode: Boolean? = null,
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
                if (faviconUrl != null) put("favicon_url", JsonPrimitive(faviconUrl))
                if (isLoading != null) put("is_loading", JsonPrimitive(isLoading))
                if (progress != null) put("progress", JsonPrimitive(progress))
                if (canGoBack != null) put("can_go_back", JsonPrimitive(canGoBack))
                if (canGoForward != null) put("can_go_forward", JsonPrimitive(canGoForward))
                if (isReaderAvailable != null) put("is_reader_available", JsonPrimitive(isReaderAvailable))
                if (isReaderActive != null) put("is_reader_active", JsonPrimitive(isReaderActive))
                if (isDesktopMode != null) put("is_desktop_mode", JsonPrimitive(isDesktopMode))
                if (isAppMode != null) put("is_app_mode", JsonPrimitive(isAppMode))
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

    override fun onPageStateChanged(
        tabId: String, url: String?, title: String?, faviconUrl: String?, isLoading: Boolean?, progress: Int?,
        canGoBack: Boolean?, canGoForward: Boolean?, isReaderAvailable: Boolean?,
        safeBrowsingThreatUrl: String?, blockedPopupUrl: String?
    ) {
        dispatchTabPatch(
            tabId = tabId, url = url, title = title, faviconUrl = faviconUrl, isLoading = isLoading,
            progress = progress, canGoBack = canGoBack, canGoForward = canGoForward,
            isReaderAvailable = isReaderAvailable, safeBrowsingThreatUrl = safeBrowsingThreatUrl,
            blockedPopupUrl = blockedPopupUrl
        )
    }

    override fun onFaviconBitmapReceived(tabId: String, url: String, bitmap: Bitmap) {
        if (!_snapshot.value.settings.autoFaviconsEnabled) return
        val host = VeyraNative.extractHost(url)
        if (host.isBlank()) return
        val tab = _snapshot.value.tabs.firstOrNull { it.id == tabId }
        if (tab?.isPrivate == true) return
        _favicons.update { current ->
            val trimmed = if (current.size > 80) {
                current.entries.drop(10).associate { it.key to it.value }
            } else current
            trimmed + (host to bitmap)
        }
        viewModelScope.launch(Dispatchers.IO) {
            val savedPath = faviconCache.saveReceivedBitmap(host, bitmap)
            if (savedPath != null) {
                val scheme = if (url.startsWith("http://")) "http" else "https"
                withContext(Dispatchers.Main) {
                    dispatchRust(
                        "upsert_favicon_entry",
                        mapOf(
                            "host" to JsonPrimitive(host),
                            "icon_url" to JsonPrimitive(tab?.faviconUrl ?: "$scheme://$host/favicon.ico"),
                            "local_path" to JsonPrimitive(savedPath),
                            "is_custom" to JsonPrimitive(false)
                        )
                    )
                }
            }
        }
    }

    override fun onFaviconUrlDiscovered(tabId: String, url: String, iconUrl: String) {
        if (!_snapshot.value.settings.autoFaviconsEnabled) return
        val host = VeyraNative.extractHost(url)
        if (host.isBlank()) return
        val tab = _snapshot.value.tabs.firstOrNull { it.id == tabId }
        if (tab?.isPrivate == true) return
        val snap = _snapshot.value
        val existing = snap.faviconCache.firstOrNull { it.host == host }
        val ttl = snap.settings.faviconCacheTtlHours
        viewModelScope.launch(Dispatchers.IO) {
            val localPath = faviconCache.fetchAndCacheIcon(host, iconUrl, existing, ttl)
            val cachedBmp = faviconCache.getDiskOrMemoryBitmap(host)
            withContext(Dispatchers.Main) {
                if (cachedBmp != null) {
                    _favicons.update { it + (host to cachedBmp) }
                }
                dispatchRust(
                    "upsert_favicon_entry",
                    mapOf(
                        "host" to JsonPrimitive(host),
                        "icon_url" to JsonPrimitive(iconUrl),
                        "local_path" to (localPath?.let { JsonPrimitive(it) } ?: JsonNull),
                        "is_custom" to JsonPrimitive(false)
                    )
                )
            }
        }
    }

    override fun onExtensionExecutionResults(pageUrl: String, jsonResult: String) {
        val host = VeyraNative.extractHost(pageUrl).ifBlank { pageUrl }
        val unquoted = VeyraWebViewPool.unquoteJsString(jsonResult)
        runCatching {
            val arr = JSONArray(unquoted)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                dispatchRust(
                    "log_extension_execution",
                    mapOf(
                        "extension_id" to JsonPrimitive(obj.optString("id")),
                        "extension_name" to JsonPrimitive(obj.optString("name")),
                        "host" to JsonPrimitive(host),
                        "status" to JsonPrimitive(obj.optString("status", "Applied")),
                        "message" to JsonPrimitive(obj.optString("message", "OK"))
                    )
                )
            }
        }
    }

    override fun onPageVisited(title: String, url: String) {
        val tabFav = _snapshot.value.tabs.firstOrNull { it.url == url }?.faviconUrl
        dispatchRust(
            "record_visit",
            buildMap {
                put("title", JsonPrimitive(title))
                put("url", JsonPrimitive(url))
                put("favicon_url", tabFav?.let { JsonPrimitive(it) } ?: JsonNull)
            }
        )
    }

    override fun onBlockedResource(tabId: String, category: Int) {
        dispatchRust("record_blocked", mapOf("tab_id" to JsonPrimitive(tabId), "category" to JsonPrimitive(category)))
    }

    override fun onNetworkLog(url: String, method: String, resourceType: String, blocked: Boolean) {
        dispatchRust(
            "log_network",
            mapOf("url" to JsonPrimitive(url), "method" to JsonPrimitive(method), "resource_type" to JsonPrimitive(resourceType), "blocked" to JsonPrimitive(blocked))
        )
    }

    override fun onConsoleLog(level: String, message: String, source: String, line: Int) {
        dispatchRust(
            "log_console",
            mapOf("level" to JsonPrimitive(level), "message" to JsonPrimitive(message), "source" to JsonPrimitive(source), "line" to JsonPrimitive(line))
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
        return runCatching { onLaunchFilePicker?.invoke(params.createIntent()); true }
            .getOrElse { fileChooserCallback = null; false }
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
                connectTimeout = 2500; readTimeout = 2500; setRequestProperty("User-Agent", "Mozilla/5.0")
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
