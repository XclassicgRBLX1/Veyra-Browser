package com.veyra.browser

import android.app.SearchManager
import android.content.Intent
import android.os.Bundle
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

        vm.onLaunchFilePicker = { intent ->
            filePickerLauncher.launch(intent)
        }

        handleIncomingIntent(intent)

        setContent {
            val settings by vm.settings.collectAsState()
            val tabs by vm.tabs.collectAsState()
            val activeTabId by vm.activeTabId.collectAsState()
            val isFullscreen by vm.isFullscreen.collectAsState()
            val customVideo by vm.customVideoView.collectAsState()
            val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()

            LaunchedEffect(isFullscreen, customVideo) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (isFullscreen || customVideo != null) {
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
            }

            VeyraTheme(settings = settings, isPrivateMode = activeTab.isPrivate) {
                BrowserScreen(
                    vm = vm,
                    focusAddressTrigger = focusAddressTrigger
                )
            }
        }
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

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val url = intent.dataString
                if (!url.isNullOrBlank()) {
                    vm.createNewTab(url = url, isPrivate = false, inBackground = false)
                }
            }
            Intent.ACTION_WEB_SEARCH -> {
                val query = intent.getStringExtra(SearchManager.QUERY)
                if (!query.isNullOrBlank()) {
                    vm.createNewTab(url = query, isPrivate = false, inBackground = false)
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            val ctrl = event.isCtrlPressed
            val shift = event.isShiftPressed
            val alt = event.isAltPressed

            when {
                ctrl && shift && event.keyCode == KeyEvent.KEYCODE_N -> {
                    vm.createNewTab(isPrivate = true)
                    return true
                }
                ctrl && shift && event.keyCode == KeyEvent.KEYCODE_T -> {
                    vm.closedTabs.value.firstOrNull()?.let { vm.restoreClosedTab(it) }
                    return true
                }
                ctrl && shift && event.keyCode == KeyEvent.KEYCODE_I -> {
                    vm.setActivePanel(ActivePanel.DEV_TOOLS)
                    return true
                }
                ctrl && event.keyCode == KeyEvent.KEYCODE_T -> {
                    vm.createNewTab(isPrivate = false)
                    return true
                }
                ctrl && event.keyCode == KeyEvent.KEYCODE_W -> {
                    vm.closeTab(vm.activeTabId.value)
                    return true
                }
                ctrl && event.keyCode == KeyEvent.KEYCODE_L -> {
                    focusAddressTrigger++
                    return true
                }
                (ctrl && event.keyCode == KeyEvent.KEYCODE_R) || event.keyCode == KeyEvent.KEYCODE_F5 -> {
                    vm.reloadOrStop()
                    return true
                }
                ctrl && event.keyCode == KeyEvent.KEYCODE_D -> {
                    vm.toggleBookmarkActive()
                    return true
                }
                ctrl && event.keyCode == KeyEvent.KEYCODE_H -> {
                    vm.setActivePanel(ActivePanel.HISTORY)
                    return true
                }
                ctrl && event.keyCode == KeyEvent.KEYCODE_J -> {
                    vm.setActivePanel(ActivePanel.DOWNLOADS)
                    return true
                }
                ctrl && event.keyCode == KeyEvent.KEYCODE_F -> {
                    vm.setFindActive(true)
                    return true
                }
                ctrl && (event.keyCode == KeyEvent.KEYCODE_EQUALS || event.keyCode == KeyEvent.KEYCODE_PLUS) -> {
                    vm.adjustZoom(10)
                    return true
                }
                ctrl && event.keyCode == KeyEvent.KEYCODE_MINUS -> {
                    vm.adjustZoom(-10)
                    return true
                }
                ctrl && event.keyCode == KeyEvent.KEYCODE_0 -> {
                    vm.adjustZoom(0, reset = true)
                    return true
                }
                event.keyCode == KeyEvent.KEYCODE_F11 -> {
                    vm.toggleFullscreen()
                    return true
                }
                alt && event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT -> {
                    vm.goBack()
                    return true
                }
                alt && event.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    vm.goForward()
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }
}
