package com.veyra.browser

import android.app.PictureInPictureParams
import android.app.SearchManager
import android.content.ComponentCallbacks2
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.KeyEvent
import android.webkit.WebChromeClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.veyra.browser.ui.ActivePanel
import com.veyra.browser.ui.BrowserViewModel
import com.veyra.browser.ui.browser.BrowserScreen
import com.veyra.browser.ui.theme.VeyraTheme

class MainActivity : ComponentActivity() {

    private val vm: BrowserViewModel by viewModels()
    private var focusAddressTrigger by mutableIntStateOf(0)

    private val filePickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
        vm.handleFileChooserResult(uris)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        vm.webViewPool.attachActivity(this)

        vm.onLaunchFilePicker = { intent -> filePickerLauncher.launch(intent) }
        vm.onRequestPip = { enterBrowserPip() }
        vm.onPinWebsiteAppShortcut = { title, url -> pinWebsiteShortcut(title, url) }

        handleIncomingIntent(intent)

        setContent {
            val snap by vm.snapshot.collectAsState()
            val isFullscreen by vm.isFullscreen.collectAsState()
            val customVideo by vm.customVideoView.collectAsState()
            val isAppMode = snap.focusedTab.isAppMode

            LaunchedEffect(isFullscreen, customVideo, isAppMode) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (isFullscreen || customVideo != null) {
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
            }

            VeyraTheme(
                settings = snap.settings,
                adaptivePalette = snap.adaptivePalette,
                glassBundle = snap.glassBundle,
                isPrivateMode = snap.activeTab.isPrivate
            ) {
                BrowserScreen(vm = vm, focusAddressTrigger = focusAddressTrigger)
            }
        }
    }

    private fun enterBrowserPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            runCatching { enterPictureInPictureMode(params) }
                .onFailure { vm.showToast("Picture-in-Picture unavailable on this device") }
        } else {
            vm.showToast("Picture-in-Picture requires Android 8.0+")
        }
    }

    private fun pinWebsiteShortcut(title: String, url: String) {
        if (ShortcutManagerCompat.isRequestPinShortcutSupported(this)) {
            val launchIntent = Intent(this, MainActivity::class.java).apply {
                action = ACTION_OPEN_WEB_APP
                data = Uri.parse(url)
                putExtra("app_title", title)
            }
            val shortcut = ShortcutInfoCompat.Builder(this, "webapp_${url.hashCode()}")
                .setShortLabel(title.take(24).ifBlank { "Web App" })
                .setIcon(IconCompat.createWithResource(this, R.mipmap.ic_launcher))
                .setIntent(launchIntent)
                .build()
            ShortcutManagerCompat.requestPinShortcut(this, shortcut, null)
            vm.showToast("Added \"$title\" to Home Screen")
        } else {
            vm.toggleAppMode()
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        vm.setInPipMode(isInPictureInPictureMode)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onStop() {
        super.onStop()
        vm.onAppBackgroundedOrExiting()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            vm.onTrimMemoryLevel()
        }
    }

    override fun onDestroy() {
        vm.webViewPool.detachActivity(applicationContext)
        super.onDestroy()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            ACTION_OPEN_WEB_APP -> {
                val url = intent.dataString
                if (!url.isNullOrBlank()) {
                    vm.createNewTab(url = url, isPrivate = false, inBackground = false, isAppMode = true)
                }
            }
            Intent.ACTION_VIEW -> {
                val url = intent.dataString
                if (!url.isNullOrBlank()) vm.createNewTab(url = url, isPrivate = false, inBackground = false)
            }
            Intent.ACTION_WEB_SEARCH -> {
                val query = intent.getStringExtra(SearchManager.QUERY)
                if (!query.isNullOrBlank()) vm.createNewTab(url = query, isPrivate = false, inBackground = false)
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val ctrl = event.isCtrlPressed
        val shift = event.isShiftPressed
        val alt = event.isAltPressed

        when {
            ctrl && shift && keyCode == KeyEvent.KEYCODE_N -> { vm.createNewTab(isPrivate = true); return true }
            ctrl && shift && keyCode == KeyEvent.KEYCODE_T -> {
                vm.snapshot.value.closedTabs.firstOrNull()?.let { vm.restoreClosedTab(it.id) }
                return true
            }
            ctrl && shift && keyCode == KeyEvent.KEYCODE_I -> { vm.setActivePanel(ActivePanel.DEV_TOOLS); return true }
            ctrl && keyCode == KeyEvent.KEYCODE_T -> { vm.createNewTab(isPrivate = false); return true }
            ctrl && keyCode == KeyEvent.KEYCODE_W -> { vm.closeTab(vm.snapshot.value.activeTabId); return true }
            ctrl && keyCode == KeyEvent.KEYCODE_L -> { focusAddressTrigger++; return true }
            (ctrl && keyCode == KeyEvent.KEYCODE_R) || keyCode == KeyEvent.KEYCODE_F5 -> { vm.reloadOrStop(); return true }
            ctrl && keyCode == KeyEvent.KEYCODE_D -> { vm.toggleBookmarkActive(); return true }
            ctrl && keyCode == KeyEvent.KEYCODE_H -> { vm.setActivePanel(ActivePanel.HISTORY); return true }
            ctrl && keyCode == KeyEvent.KEYCODE_J -> { vm.setActivePanel(ActivePanel.DOWNLOADS); return true }
            ctrl && keyCode == KeyEvent.KEYCODE_F -> { vm.setFindActive(true); return true }
            ctrl && (keyCode == KeyEvent.KEYCODE_EQUALS || keyCode == KeyEvent.KEYCODE_PLUS) -> { vm.adjustZoom(10); return true }
            ctrl && keyCode == KeyEvent.KEYCODE_MINUS -> { vm.adjustZoom(-10); return true }
            ctrl && keyCode == KeyEvent.KEYCODE_0 -> { vm.adjustZoom(0, reset = true); return true }
            keyCode == KeyEvent.KEYCODE_F11 -> { vm.toggleFullscreen(); return true }
            alt && keyCode == KeyEvent.KEYCODE_DPAD_LEFT -> { vm.goBack(); return true }
            alt && keyCode == KeyEvent.KEYCODE_DPAD_RIGHT -> { vm.goForward(); return true }
        }
        return super.onKeyDown(keyCode, event)
    }

    companion object {
        const val ACTION_OPEN_WEB_APP = "com.veyra.browser.OPEN_WEB_APP"
    }
}
