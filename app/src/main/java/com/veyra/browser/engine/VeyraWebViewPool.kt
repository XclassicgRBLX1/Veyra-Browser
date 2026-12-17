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
import com.veyra.browser.data.local.SitePermissionEntity
import com.veyra.browser.data.model.BrowserSettings
import com.veyra.browser.data.model.BrowserTab
import com.veyra.browser.data.model.PermissionPolicy
import java.util.concurrent.ConcurrentHashMap

interface WebViewCallbacks {
    fun onTabUpdated(tabId: String, updater: (BrowserTab) -> BrowserTab)
    fun onPageVisited(tabId: String, title: String, url: String)
    fun onBlockedResource(tabId: String, category: BlockCategory)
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
    val devTools: DevToolsBridge,
    private val callbacks: WebViewCallbacks
) {
    private val contextWrapper = MutableContextWrapper(appContext.applicationContext)
    private val context: Context get() = contextWrapper
    private val webViews = ConcurrentHashMap<String, WebView>()
    private val tabCurrentUrls = ConcurrentHashMap<String, String>()
    private val sitePermissionsCache = ConcurrentHashMap<String, SitePermissionEntity>()

    fun attachActivity(activity: Activity) {
        contextWrapper.baseContext = activity
    }

    fun detachActivity(appContext: Context) {
        contextWrapper.baseContext = appContext.applicationContext
    }
    private val desktopUa =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    private var defaultMobileUa: String? = null

    @Volatile
    private var currentSettings: BrowserSettings = BrowserSettings()

    fun updateSettings(settings: BrowserSettings) {
        currentSettings = settings
        webViews.forEach { (_, wv) ->
            wv.post { applySettingsToWebView(wv, settings, isPrivate = wv.tag == "private", zoomPercent = null, isDesktop = null) }
        }
    }

    fun cacheSitePermission(permission: SitePermissionEntity) {
        sitePermissionsCache[permission.origin.lowercase()] = permission
    }

    fun getWebView(tab: BrowserTab): WebView {
        return webViews[tab.id] ?: createWebView(tab).also { webViews[tab.id] = it }
    }

    fun findWebView(tabId: String): WebView? = webViews[tabId]

    fun hasWebView(tabId: String): Boolean = webViews.containsKey(tabId)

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
        val host = UrlAndSearchUtils.extractHost(wv.url ?: "")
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
            cacheMode = if (isPrivate) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
            loadsImagesAutomatically = !settings.liteModeEnabled
            if (zoomPercent != null) {
                textZoom = zoomPercent
            } else {
                textZoom = settings.defaultZoomPercent
            }
            if (isDesktop != null) {
                userAgentString = if (isDesktop) desktopUa else defaultMobileUa
            }
        }

        runCatching {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.SAFE_BROWSING_ENABLE)) {
                WebSettingsCompat.setSafeBrowsingEnabled(wv.settings, settings.safeBrowsingEnabled)
            }
            if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                val isDark = settings.themeMode != com.veyra.browser.data.model.ThemeMode.LIGHT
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
        webViews[tabId]?.let { wv ->
            wv.post {
                wv.settings.userAgentString = if (enabled) desktopUa else defaultMobileUa
                wv.reload()
            }
        }
    }

    fun hibernateTab(tabId: String) {
        tabCurrentUrls.remove(tabId)
        val wv = webViews.remove(tabId) ?: return
        wv.post {
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.stopLoading()
            wv.onPause()
            wv.destroy()
        }
    }

    fun destroyTab(tabId: String) {
        hibernateTab(tabId)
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

                // Threat heuristic guard
                if (currentSettings.safeBrowsingEnabled) {
                    val assessment = SafeBrowsingGuard.assessUrl(url)
                    if (assessment.isDangerous) {
                        callbacks.onTabUpdated(tabId) {
                            it.copy(safeBrowsingThreatUrl = url, isLoading = false)
                        }
                        return true
                    }
                }

                if (scheme == "http" || scheme == "https" || scheme == "about" || scheme == "data") {
                    return false
                }

                // Handle external app schemes (mailto, tel, intent) safely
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
                // NEVER touch WebView methods on Chrome_IOThread; read cached tab URL instead
                val currentPageUrl = tabCurrentUrls[tabId] ?: ""
                val pageHost = UrlAndSearchUtils.extractHost(currentPageUrl)
                val sitePerm = sitePermissionsCache[pageHost]
                val shieldOn = sitePerm?.adShieldEnabled ?: true

                val category = if (shieldOn) {
                    AdTrackerBlocker.classifyRequest(
                        requestUrl = reqUrl,
                        pageHost = pageHost,
                        blockAds = currentSettings.adBlockEnabled,
                        blockTrackers = currentSettings.trackerBlockEnabled
                    )
                } else {
                    BlockCategory.NONE
                }

                val isBlocked = category != BlockCategory.NONE
                devTools.logNetwork(
                    url = reqUrl,
                    method = request.method ?: "GET",
                    resourceType = if (request.isForMainFrame) "document" else "subresource",
                    blocked = isBlocked
                )

                if (isBlocked) {
                    callbacks.onBlockedResource(tabId, category)
                    return AdTrackerBlocker.emptyBlockedResponse()
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                val currentUrl = url ?: return
                tabCurrentUrls[tabId] = currentUrl
                callbacks.onTabUpdated(tabId) {
                    it.copy(
                        url = currentUrl,
                        isStartPage = false,
                        isLoading = true,
                        progress = 12,
                        canGoBack = view?.canGoBack() ?: false,
                        canGoForward = view?.canGoForward() ?: false,
                        isReaderModeAvailable = false,
                        isReaderModeActive = false,
                        safeBrowsingThreatUrl = null
                    )
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                val wv = view ?: return
                val finishedUrl = url ?: wv.url ?: ""
                tabCurrentUrls[tabId] = finishedUrl
                val title = wv.title?.takeIf { it.isNotBlank() }
                    ?: UrlAndSearchUtils.formatDisplayHost(finishedUrl)

                callbacks.onTabUpdated(tabId) {
                    it.copy(
                        url = finishedUrl,
                        title = title,
                        isLoading = false,
                        progress = 100,
                        canGoBack = wv.canGoBack(),
                        canGoForward = wv.canGoForward()
                    )
                }

                if (!isPrivate && finishedUrl.startsWith("http")) {
                    callbacks.onPageVisited(tabId, title, finishedUrl)
                }

                // Inject cosmetic ad hiding if enabled
                val host = UrlAndSearchUtils.extractHost(finishedUrl)
                val siteShield = sitePermissionsCache[host]?.adShieldEnabled ?: true
                if (currentSettings.adBlockEnabled && siteShield) {
                    wv.evaluateJavascript(AdTrackerBlocker.COSMETIC_AD_HIDE_JS, null)
                }

                // Inject force zoom viewport override if enabled in Accessibility
                if (currentSettings.forceEnableZoom) {
                    wv.evaluateJavascript(
                        "(function(){var m=document.querySelector('meta[name=viewport]');if(m){m.setAttribute('content','width=device-width,initial-scale=1,user-scalable=yes');}})();",
                        null
                    )
                }

                // Inject autofill form hook
                if (!isPrivate && (currentSettings.autofillEnabled || currentSettings.savePasswordsPrompt)) {
                    wv.evaluateJavascript(AutofillScripts.HOOK_FORMS_JS, null)
                }

                // Check if Reader Mode is suitable for this page
                wv.evaluateJavascript(ReaderModeExtractor.CHECK_READABLE_JS) { result ->
                    val readable = result?.contains("true") == true
                    callbacks.onTabUpdated(tabId) { it.copy(isReaderModeAvailable = readable) }
                }

                // Capture live thumbnail for Tab Switcher
                captureThumbnail(tabId, wv)
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true) {
                    callbacks.onTabUpdated(tabId) { it.copy(isLoading = false, progress = 100) }
                    devTools.logConsole(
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
                        callbacks.onTabUpdated(tabId) {
                            it.copy(safeBrowsingThreatUrl = url, isLoading = false)
                        }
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
                callbacks.onTabUpdated(tabId) {
                    it.copy(
                        progress = newProgress,
                        isLoading = newProgress in 1..99,
                        canGoBack = view?.canGoBack() ?: it.canGoBack,
                        canGoForward = view?.canGoForward() ?: it.canGoForward
                    )
                }
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) {
                    callbacks.onTabUpdated(tabId) { it.copy(title = title) }
                }
            }

            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                consoleMessage?.let {
                    devTools.logConsole(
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
                val hitResult = view?.hitTestResult
                val targetUrl = hitResult?.extra
                val host = UrlAndSearchUtils.extractHost(view?.url ?: "")
                val popupsAllowed = sitePermissionsCache[host]?.popupsAllowed == true

                if (currentSettings.popupBlockEnabled && !popupsAllowed && !isUserGesture) {
                    callbacks.onTabUpdated(tabId) {
                        it.copy(
                            blockedPopupsCount = it.blockedPopupsCount + 1,
                            lastBlockedPopupUrl = targetUrl
                        )
                    }
                    return false
                }

                if (!targetUrl.isNullOrBlank() && URLUtil.isNetworkUrl(targetUrl)) {
                    callbacks.onOpenNewTab(targetUrl, isPrivate, false)
                    return false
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
                val host = UrlAndSearchUtils.extractHost(orig)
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
                val host = UrlAndSearchUtils.extractHost(orig)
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
            val scale = 0.28f
            val w = (wv.width * scale).toInt().coerceIn(120, 400)
            val h = (wv.height * scale).toInt().coerceIn(160, 640)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565)
            val canvas = Canvas(bmp)
            canvas.scale(scale, scale)
            wv.draw(canvas)
            callbacks.onThumbnailCaptured(tabId, bmp)
        }
    }
}
