package com.veyra.browser.engine

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.MutableContextWrapper
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.SafeBrowsingResponse
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.veyra.browser.rust.BrowserSettings
import com.veyra.browser.rust.BrowserTab
import com.veyra.browser.rust.DevToolsDomSummary
import com.veyra.browser.rust.PermissionPolicy
import com.veyra.browser.rust.SitePermission
import com.veyra.browser.rust.ThemeMode
import com.veyra.browser.rust.VeyraNative
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap

interface WebViewCallbacks {
    fun onPageStateChanged(
        tabId: String,
        url: String? = null,
        title: String? = null,
        faviconUrl: String? = null,
        isLoading: Boolean? = null,
        progress: Int? = null,
        canGoBack: Boolean? = null,
        canGoForward: Boolean? = null,
        isReaderAvailable: Boolean? = null,
        safeBrowsingThreatUrl: String? = null,
        blockedPopupUrl: String? = null
    )
    fun onFaviconBitmapReceived(tabId: String, url: String, bitmap: Bitmap)
    fun onFaviconUrlDiscovered(tabId: String, url: String, iconUrl: String)
    fun onExtensionExecutionResults(pageUrl: String, jsonResult: String)
    fun onPageVisited(title: String, url: String)
    fun onBlockedResource(tabId: String, category: Int)
    fun onNetworkLog(url: String, method: String, resourceType: String, blocked: Boolean)
    fun onConsoleLog(level: String, message: String, source: String, line: Int)
    fun onOpenNewTab(url: String, isPrivate: Boolean, inBackground: Boolean)
    fun onDownloadRequested(
        tabId: String,
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimeType: String?
    )
    fun onShowFileChooser(
        callback: ValueCallback<Array<Uri>>,
        params: WebChromeClient.FileChooserParams
    ): Boolean
    fun onSitePermissionPrompt(
        origin: String,
        permissionType: String,
        onDecision: (allow: Boolean, remember: Boolean) -> Unit
    )
    fun onCredentialCaptured(origin: String, username: String, password: String)
    fun onLoginFieldFocused(origin: String)
    fun onEnterCustomFullscreen(view: View, callback: WebChromeClient.CustomViewCallback)
    fun onExitCustomFullscreen()
    fun onThumbnailCaptured(tabId: String, bitmap: Bitmap)
}

class VeyraWebViewPool(
    appContext: Context,
    private val callbacks: WebViewCallbacks
) {
    private val contextWrapper = MutableContextWrapper(appContext.applicationContext)
    private val context: Context get() = contextWrapper
    private val webViews = ConcurrentHashMap<String, WebView>()
    private val tabCurrentUrls = ConcurrentHashMap<String, String>()
    private val tabDesktopMode = ConcurrentHashMap<String, Boolean>()
    private val sitePermissionsCache = ConcurrentHashMap<String, SitePermission>()
    private val desktopUa =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    private var defaultMobileUa: String? = null

    @Volatile
    private var currentSettings: BrowserSettings = BrowserSettings()

    fun attachActivity(activity: Activity) {
        contextWrapper.baseContext = activity
    }

    fun detachActivity(appContext: Context) {
        contextWrapper.baseContext = appContext.applicationContext
    }

    fun updateSettings(settings: BrowserSettings) {
        currentSettings = settings
        webViews.forEach { (_, wv) ->
            wv.post { applySettingsToWebView(wv, settings, isPrivate = wv.tag == "private", zoomPercent = null, isDesktop = null) }
        }
    }

    fun syncSitePermissions(list: List<SitePermission>) {
        sitePermissionsCache.clear()
        list.forEach { sitePermissionsCache[it.origin.lowercase()] = it }
    }

    fun getWebView(tab: BrowserTab): WebView {
        return webViews[tab.id] ?: createWebView(tab).also { webViews[tab.id] = it }
    }

    fun findWebView(tabId: String): WebView? = webViews[tabId]

    fun hasWebView(tabId: String): Boolean = webViews.containsKey(tabId)

    /**
     * Low-RAM Android optimization: pause/hibernate all background WebViews when OS requests memory trim.
     */
    fun trimMemory(activeTabId: String) {
        webViews.keys.toList().forEach { id ->
            if (id != activeTabId) {
                destroyTab(id)
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(tab: BrowserTab): WebView {
        val wv = WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            tag = if (tab.isPrivate) "private" else "normal"
            isFocusable = true
            isFocusableInTouchMode = true
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            if (defaultMobileUa == null) {
                defaultMobileUa = settings.userAgentString
            }
        }

        val autofillInterface = AutofillJsInterface(
            onCredentialCaptured = { origin, user, pass ->
                if (!tab.isPrivate && currentSettings.savePasswordsPrompt) {
                    callbacks.onCredentialCaptured(origin, user, pass)
                }
            },
            onLoginFormFocused = { origin ->
                if (!tab.isPrivate && currentSettings.autofillEnabled) {
                    callbacks.onLoginFieldFocused(origin)
                }
            }
        )
        wv.addJavascriptInterface(autofillInterface, "VeyraAutofill")

        applySettingsToWebView(
            wv = wv,
            settings = currentSettings,
            isPrivate = tab.isPrivate,
            zoomPercent = tab.zoomPercent,
            isDesktop = tab.isDesktopMode
        )
        tabDesktopMode[tab.id] = tab.isDesktopMode
        if (tab.isDesktopMode) {
            wv.setInitialScale(45)
        }

        wv.webViewClient = createWebViewClient(tab.id, tab.isPrivate)
        wv.webChromeClient = createWebChromeClient(tab.id, tab.isPrivate)

        wv.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            callbacks.onDownloadRequested(tab.id, url, userAgent, contentDisposition, mimeType)
        }

        if (!tab.isStartPage && tab.url.isNotBlank()) {
            loadUrl(tab.id, tab.url)
        }
        return wv
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun applySettingsToWebView(
        wv: WebView,
        settings: BrowserSettings,
        isPrivate: Boolean,
        zoomPercent: Int?,
        isDesktop: Boolean?
    ) {
        val host = VeyraNative.extractHost(tabCurrentUrls.values.firstOrNull() ?: "")
        val sitePerm = sitePermissionsCache[host]

        wv.settings.apply {
            javaScriptEnabled = sitePerm?.javascriptEnabled ?: true
            domStorageEnabled = !isPrivate
            databaseEnabled = !isPrivate
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            setSupportZoom(true)
            allowFileAccess = false
            allowContentAccess = true
            mediaPlaybackRequiresUserGesture = true
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically =
                !(settings.popupBlockEnabled && sitePerm?.popupsAllowed != true)
            mixedContentMode = if (settings.httpsFirstEnabled) {
                WebSettings.MIXED_CONTENT_NEVER_ALLOW
            } else {
                WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            }
            cacheMode = if (isPrivate || !settings.preloadPagesEnabled) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
            loadsImagesAutomatically = !settings.liteModeEnabled
            textZoom = zoomPercent ?: settings.defaultZoomPercent
            if (isDesktop != null) {
                userAgentString = if (isDesktop) desktopUa else defaultMobileUa
                if (isDesktop) {
                    layoutAlgorithm = WebSettings.LayoutAlgorithm.NORMAL
                }
            }
        }

        runCatching {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.SAFE_BROWSING_ENABLE)) {
                WebSettingsCompat.setSafeBrowsingEnabled(wv.settings, settings.safeBrowsingEnabled)
            }
            if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                val isDark = settings.themeMode != ThemeMode.LIGHT
                WebSettingsCompat.setAlgorithmicDarkeningAllowed(wv.settings, isDark)
            }
        }

        runCatching {
            val cookieManager = CookieManager.getInstance()
            val allowCookies = !isPrivate && (sitePerm?.cookiesEnabled ?: true)
            cookieManager.setAcceptCookie(allowCookies || isPrivate)
            cookieManager.setAcceptThirdPartyCookies(
                wv,
                allowCookies && !settings.blockThirdPartyCookies
            )
        }
    }

    fun loadUrl(tabId: String, rawUrl: String) {
        tabCurrentUrls[tabId] = rawUrl
        val wv = webViews[tabId] ?: return
        val headers = mutableMapOf<String, String>()
        if (currentSettings.doNotTrackEnabled) {
            headers["DNT"] = "1"
            headers["Sec-GPC"] = "1"
        }
        if (tabDesktopMode[tabId] == true) {
            headers["Sec-CH-UA-Mobile"] = "?0"
            headers["Sec-CH-UA-Platform"] = "\"Windows\""
        }
        wv.post {
            if (headers.isEmpty()) wv.loadUrl(rawUrl) else wv.loadUrl(rawUrl, headers)
        }
    }

    fun applyZoom(tabId: String, zoomPercent: Int) {
        webViews[tabId]?.let { wv ->
            wv.post { wv.settings.textZoom = zoomPercent.coerceIn(50, 200) }
        }
    }

    fun applyDesktopMode(tabId: String, enabled: Boolean) {
        tabDesktopMode[tabId] = enabled
        val wv = webViews[tabId] ?: return
        wv.post {
            wv.settings.userAgentString = if (enabled) desktopUa else defaultMobileUa
            wv.settings.useWideViewPort = true
            wv.settings.loadWithOverviewMode = true
            wv.setInitialScale(if (enabled) 45 else 0)
            val current = wv.url
            if (!current.isNullOrBlank()) {
                val headers = mutableMapOf<String, String>()
                if (currentSettings.doNotTrackEnabled) {
                    headers["DNT"] = "1"
                    headers["Sec-GPC"] = "1"
                }
                if (enabled) {
                    headers["Sec-CH-UA-Mobile"] = "?0"
                    headers["Sec-CH-UA-Platform"] = "\"Windows\""
                }
                // Strip m. subdomain if switching to desktop so sites serve desktop URL cleanly
                val targetUrl = if (enabled && current.contains("://m.")) {
                    current.replaceFirst("://m.", "://www.")
                } else {
                    current
                }
                wv.loadUrl(targetUrl, headers)
            } else {
                wv.reload()
            }
        }
    }

    fun destroyTab(tabId: String) {
        tabCurrentUrls.remove(tabId)
        tabDesktopMode.remove(tabId)
        val wv = webViews.remove(tabId) ?: return
        wv.post {
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.stopLoading()
            wv.onPause()
            wv.removeJavascriptInterface("VeyraAutofill")
            wv.destroy()
        }
    }

    fun destroyAll() {
        webViews.keys.toList().forEach { destroyTab(it) }
    }

    fun clearBrowsingCache(includeCookies: Boolean) {
        webViews.values.forEach { wv ->
            wv.post {
                wv.clearCache(true)
                wv.clearFormData()
            }
        }
        if (includeCookies) {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
    }

    private fun createWebViewClient(tabId: String, isPrivate: Boolean): WebViewClient {
        return object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val url = request?.url?.toString() ?: return false
                val scheme = request.url?.scheme?.lowercase() ?: ""

                if (currentSettings.safeBrowsingEnabled) {
                    val reason = VeyraNative.assessUrlThreat(url)
                    if (reason.isNotBlank()) {
                        callbacks.onPageStateChanged(tabId, isLoading = false, safeBrowsingThreatUrl = url)
                        return true
                    }
                }

                if (scheme == "http" || scheme == "https" || scheme == "about" || scheme == "data") {
                    return false
                }

                runCatching {
                    val intent = if (scheme == "intent") {
                        Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
                    } else {
                        Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    }
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                }
                return true
            }

            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val reqUrl = request?.url?.toString() ?: return null
                val currentPageUrl = tabCurrentUrls[tabId] ?: ""
                val pageHost = VeyraNative.extractHost(currentPageUrl)
                val sitePerm = sitePermissionsCache[pageHost]
                val shieldOn = sitePerm?.adShieldEnabled ?: true

                val category = if (shieldOn && VeyraNative.isNativeLoaded) {
                    VeyraNative.classifyRequest(
                        requestUrl = reqUrl,
                        pageHost = pageHost,
                        blockAds = currentSettings.adBlockEnabled,
                        blockTrackers = currentSettings.trackerBlockEnabled
                    )
                } else {
                    0
                }

                val isBlocked = category != 0
                callbacks.onNetworkLog(
                    url = reqUrl,
                    method = request.method ?: "GET",
                    resourceType = if (request.isForMainFrame) "document" else "subresource",
                    blocked = isBlocked
                )

                if (isBlocked) {
                    callbacks.onBlockedResource(tabId, category)
                    return WebResourceResponse(
                        "text/plain",
                        "utf-8",
                        200,
                        "Blocked by VEYRA Rust Shield",
                        mapOf("X-Veyra-Shield" to "blocked"),
                        ByteArrayInputStream(ByteArray(0))
                    )
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                val currentUrl = url ?: return
                tabCurrentUrls[tabId] = currentUrl
                callbacks.onPageStateChanged(
                    tabId = tabId,
                    url = currentUrl,
                    isLoading = true,
                    progress = 12,
                    canGoBack = view?.canGoBack() ?: false,
                    canGoForward = view?.canGoForward() ?: false,
                    isReaderAvailable = false
                )
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                val wv = view ?: return
                val finishedUrl = url ?: wv.url ?: ""
                tabCurrentUrls[tabId] = finishedUrl
                val title = wv.title?.takeIf { it.isNotBlank() }
                    ?: VeyraNative.formatDisplayHost(finishedUrl)

                callbacks.onPageStateChanged(
                    tabId = tabId,
                    url = finishedUrl,
                    title = title,
                    isLoading = false,
                    progress = 100,
                    canGoBack = wv.canGoBack(),
                    canGoForward = wv.canGoForward()
                )

                if (!isPrivate && finishedUrl.startsWith("http")) {
                    callbacks.onPageVisited(title, finishedUrl)
                }

                val host = VeyraNative.extractHost(finishedUrl)
                val siteShield = sitePermissionsCache[host]?.adShieldEnabled ?: true
                if (currentSettings.adBlockEnabled && siteShield) {
                    wv.evaluateJavascript(COSMETIC_AD_HIDE_JS, null)
                }

                if (tabDesktopMode[tabId] == true) {
                    wv.evaluateJavascript(DESKTOP_VIEWPORT_JS, null)
                } else if (currentSettings.forceEnableZoom) {
                    wv.evaluateJavascript(
                        "(function(){var m=document.querySelector('meta[name=viewport]');if(m){m.setAttribute('content','width=device-width,initial-scale=1,user-scalable=yes');}})();",
                        null
                    )
                }

                // Run active Rust-managed Browser Extensions (CSS & JS content scripts)
                val extScript = VeyraNative.getExtensionScriptForUrl(finishedUrl)
                if (extScript.isNotBlank()) {
                    wv.evaluateJavascript(extScript) { resJson ->
                        if (!resJson.isNullOrBlank() && resJson != "null") {
                            callbacks.onExtensionExecutionResults(finishedUrl, resJson)
                        }
                    }
                }

                if (!isPrivate && (currentSettings.autofillEnabled || currentSettings.savePasswordsPrompt)) {
                    wv.evaluateJavascript(AutofillScripts.HOOK_FORMS_JS, null)
                }

                wv.evaluateJavascript(ReaderModeExtractor.CHECK_READABLE_JS) { result ->
                    val readable = result?.contains("true") == true
                    callbacks.onPageStateChanged(tabId, isReaderAvailable = readable)
                }

                // Extract crisp <link rel="icon">, SVG, PNG, or apple-touch-icon from the live DOM
                if (currentSettings.autoFaviconsEnabled && !isPrivate) {
                    wv.evaluateJavascript(FAVICON_EXTRACT_JS) { rawIcon ->
                        val iconUrl = unquoteJsString(rawIcon).trim().takeIf {
                            it.startsWith("http://") || it.startsWith("https://")
                        }
                        if (!iconUrl.isNullOrBlank()) {
                            callbacks.onPageStateChanged(tabId, faviconUrl = iconUrl)
                            callbacks.onFaviconUrlDiscovered(tabId, finishedUrl, iconUrl)
                        }
                    }
                }

                captureThumbnail(tabId, wv)
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true) {
                    callbacks.onPageStateChanged(tabId, isLoading = false, progress = 100)
                    callbacks.onConsoleLog(
                        level = "ERROR",
                        message = "Load failed (${error?.errorCode}): ${error?.description}",
                        source = request.url?.toString() ?: "",
                        line = 0
                    )
                }
            }

            override fun onSafeBrowsingHit(
                view: WebView?,
                request: WebResourceRequest?,
                threatType: Int,
                callback: SafeBrowsingResponse?
            ) {
                val url = request?.url?.toString() ?: ""
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    if (currentSettings.safeBrowsingEnabled) {
                        callback?.backToSafety(true)
                        callbacks.onPageStateChanged(tabId, isLoading = false, safeBrowsingThreatUrl = url)
                    } else {
                        callback?.proceed(true)
                    }
                } else {
                    super.onSafeBrowsingHit(view, request, threatType, callback)
                }
            }
        }
    }

    private fun createWebChromeClient(tabId: String, isPrivate: Boolean): WebChromeClient {
        return object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                callbacks.onPageStateChanged(
                    tabId = tabId,
                    progress = newProgress,
                    isLoading = newProgress in 1..99,
                    canGoBack = view?.canGoBack(),
                    canGoForward = view?.canGoForward()
                )
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) {
                    callbacks.onPageStateChanged(tabId, title = title)
                }
            }

            override fun onReceivedIcon(view: WebView?, icon: Bitmap?) {
                if (currentSettings.autoFaviconsEnabled && icon != null && !icon.isRecycled) {
                    val pageUrl = tabCurrentUrls[tabId] ?: view?.url ?: ""
                    callbacks.onFaviconBitmapReceived(tabId, pageUrl, icon)
                }
            }

            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                consoleMessage?.let {
                    callbacks.onConsoleLog(
                        level = it.messageLevel().name,
                        message = it.message(),
                        source = it.sourceId() ?: "",
                        line = it.lineNumber()
                    )
                }
                return true
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                val targetUrl = view?.hitTestResult?.extra
                val host = VeyraNative.extractHost(tabCurrentUrls[tabId] ?: "")
                val popupsAllowed = sitePermissionsCache[host]?.popupsAllowed == true

                if (currentSettings.popupBlockEnabled && !popupsAllowed && !isUserGesture) {
                    callbacks.onPageStateChanged(tabId, blockedPopupUrl = targetUrl ?: "")
                    return false
                }

                if (!targetUrl.isNullOrBlank() && URLUtil.isNetworkUrl(targetUrl)) {
                    callbacks.onOpenNewTab(targetUrl, isPrivate, false)
                }
                return false
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                if (filePathCallback == null || fileChooserParams == null) return false
                return callbacks.onShowFileChooser(filePathCallback, fileChooserParams)
            }

            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback?
            ) {
                val orig = origin ?: return
                val host = VeyraNative.extractHost(orig)
                val saved = sitePermissionsCache[host]?.locationPolicy ?: PermissionPolicy.ASK
                when (saved) {
                    PermissionPolicy.ALLOW -> callback?.invoke(orig, true, false)
                    PermissionPolicy.BLOCK -> callback?.invoke(orig, false, false)
                    PermissionPolicy.ASK -> callbacks.onSitePermissionPrompt(orig, "Location") { allow, _ ->
                        callback?.invoke(orig, allow, false)
                    }
                }
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                val req = request ?: return
                val orig = req.origin?.toString() ?: ""
                val host = VeyraNative.extractHost(orig)
                val sitePerm = sitePermissionsCache[host]

                val needsCamera = req.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)
                val needsMic = req.resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)
                if (!needsCamera && !needsMic) {
                    req.deny()
                    return
                }
                val policy = when {
                    needsCamera && sitePerm?.cameraPolicy == PermissionPolicy.BLOCK -> PermissionPolicy.BLOCK
                    needsMic && sitePerm?.micPolicy == PermissionPolicy.BLOCK -> PermissionPolicy.BLOCK
                    needsCamera && sitePerm?.cameraPolicy == PermissionPolicy.ALLOW -> PermissionPolicy.ALLOW
                    needsMic && sitePerm?.micPolicy == PermissionPolicy.ALLOW -> PermissionPolicy.ALLOW
                    else -> PermissionPolicy.ASK
                }
                when (policy) {
                    PermissionPolicy.ALLOW -> req.grant(req.resources)
                    PermissionPolicy.BLOCK -> req.deny()
                    PermissionPolicy.ASK -> {
                        val label = listOfNotNull(
                            if (needsCamera) "Camera" else null,
                            if (needsMic) "Microphone" else null
                        ).joinToString(" & ")
                        callbacks.onSitePermissionPrompt(orig, label) { allow, _ ->
                            if (allow) req.grant(req.resources) else req.deny()
                        }
                    }
                }
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view != null && callback != null) {
                    callbacks.onEnterCustomFullscreen(view, callback)
                }
            }

            override fun onHideCustomView() {
                callbacks.onExitCustomFullscreen()
            }
        }
    }

    private fun captureThumbnail(tabId: String, wv: WebView) {
        if (wv.width <= 0 || wv.height <= 0) return
        runCatching {
            val scale = 0.24f
            val w = (wv.width * scale).toInt().coerceIn(96, 320)
            val h = (wv.height * scale).toInt().coerceIn(140, 520)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565)
            val canvas = Canvas(bmp)
            canvas.scale(scale, scale)
            wv.draw(canvas)
            callbacks.onThumbnailCaptured(tabId, bmp)
        }
    }

    companion object {
        private const val DESKTOP_VIEWPORT_JS = """
            (function() {
                try {
                    var m = document.querySelector('meta[name="viewport"]');
                    if (!m) {
                        m = document.createElement('meta');
                        m.name = 'viewport';
                        (document.head || document.documentElement).appendChild(m);
                    }
                    m.setAttribute('content', 'width=1280, initial-scale=0.35, user-scalable=yes');
                } catch (e) {}
            })();
        """

        private const val COSMETIC_AD_HIDE_JS = """
            (function() {
                if (window.__veyraCosmeticApplied) return;
                window.__veyraCosmeticApplied = true;
                var style = document.createElement('style');
                style.id = 'veyra-adblock-style';
                style.textContent = [
                    'ins.adsbygoogle',
                    '[id^="google_ads_iframe"]',
                    '[id^="div-gpt-ad"]',
                    '.ad-container, .ad-banner, .sponsored-ad, .taboola-widget, .outbrain-widget',
                    '[data-ad-slot], [data-google-query-id]'
                ].join(',') + ' { display: none !important; height: 0 !important; min-height: 0 !important; }';
                (document.head || document.documentElement).appendChild(style);
            })();
        """

        const val INSPECT_DOM_JS = """
            (function() {
                try {
                    var html = document.documentElement ? document.documentElement.outerHTML : '';
                    return JSON.stringify({
                        title: document.title || '',
                        url: location.href || '',
                        nodeCount: document.getElementsByTagName('*').length,
                        scriptCount: document.scripts.length,
                        styleCount: document.styleSheets.length,
                        imageCount: document.images.length,
                        linkCount: document.links.length,
                        htmlPreview: html.substring(0, 6000)
                    });
                } catch (e) { return JSON.stringify({ error: String(e) }); }
            })();
        """

        const val INSPECT_STORAGE_JS = """
            (function() {
                try {
                    var ls = {};
                    for (var i = 0; i < localStorage.length; i++) {
                        var k = localStorage.key(i);
                        ls[k] = localStorage.getItem(k);
                    }
                    return JSON.stringify({ cookies: document.cookie || '', localStorage: ls, sessionStorageCount: sessionStorage.length }, null, 2);
                } catch (e) { return JSON.stringify({ error: String(e) }); }
            })();
        """

        const val FAVICON_EXTRACT_JS = """
            (function() {
                try {
                    var links = Array.prototype.slice.call(document.querySelectorAll("link[rel]"));
                    var best = '';
                    var priority = ['apple-touch-icon', 'icon', 'shortcut icon', 'mask-icon'];
                    for (var p = 0; p < priority.length; p++) {
                        for (var i = 0; i < links.length; i++) {
                            var rel = (links[i].getAttribute('rel') || '').toLowerCase();
                            if (rel.indexOf(priority[p]) !== -1 && links[i].href) {
                                best = links[i].href;
                                break;
                            }
                        }
                        if (best) break;
                    }
                    return best || (location.origin + '/favicon.ico');
                } catch (e) { return ''; }
            })();
        """

        fun parseDomSummary(rawJsResult: String?): DevToolsDomSummary? {
            if (rawJsResult.isNullOrBlank() || rawJsResult == "null") return null
            return runCatching {
                val unquoted = if (rawJsResult.startsWith("\"")) {
                    JSONObject("{\"v\":$rawJsResult}").getString("v")
                } else rawJsResult
                val obj = JSONObject(unquoted)
                if (obj.has("error")) return null
                DevToolsDomSummary(
                    title = obj.optString("title"),
                    url = obj.optString("url"),
                    nodeCount = obj.optInt("nodeCount"),
                    scriptCount = obj.optInt("scriptCount"),
                    styleCount = obj.optInt("styleCount"),
                    imageCount = obj.optInt("imageCount"),
                    linkCount = obj.optInt("linkCount"),
                    htmlPreview = obj.optString("htmlPreview")
                )
            }.getOrNull()
        }

        fun unquoteJsString(raw: String?): String {
            if (raw == null || raw == "null") return "null"
            return runCatching {
                if (raw.startsWith("\"")) JSONObject("{\"v\":$raw}").getString("v") else raw
            }.getOrDefault(raw)
        }
    }
}
