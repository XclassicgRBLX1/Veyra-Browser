package com.veyra.browser

import com.veyra.browser.engine.ReaderModeExtractor
import com.veyra.browser.engine.VeyraWebViewPool
import com.veyra.browser.rust.BrowserExtension
import com.veyra.browser.rust.BrowserSettings
import com.veyra.browser.rust.BrowserSnapshot
import com.veyra.browser.rust.BrowserTab
import com.veyra.browser.rust.CommandActionConfig
import com.veyra.browser.rust.CustomCommandShortcut
import com.veyra.browser.rust.CustomThemePreset
import com.veyra.browser.rust.DownloadItem
import com.veyra.browser.rust.DownloadStatus
import com.veyra.browser.rust.ExtensionExecutionLog
import com.veyra.browser.rust.ExtensionProfile
import com.veyra.browser.rust.FaviconEntry
import com.veyra.browser.rust.QuickNote
import com.veyra.browser.rust.ReadingListItem
import com.veyra.browser.rust.SearchEngine
import com.veyra.browser.rust.SplitScreenState
import com.veyra.browser.rust.TabGroup
import com.veyra.browser.rust.VeyraNative
import com.veyra.browser.rust.Workspace
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RustBridgeAndParserTest {

    @Test
    fun settingsSerializationMatchesRustSchema() {
        val custom = SearchEngine(
            id = "kagi",
            name = "Kagi",
            searchUrlTemplate = "https://kagi.com/search?q=%s",
            badge = "K",
            isCustom = true
        )
        val original = BrowserSettings(
            selectedSearchEngineId = "kagi",
            customSearchEngines = listOf(custom),
            defaultZoomPercent = 120,
            maxConcurrentDownloads = 4,
            customCornerRadiusDp = 22f,
            liquidGlassEnabled = false,
            autoFaviconsEnabled = false,
            fallbackIconStyle = "crystal"
        )
        val encoded = VeyraNative.json.encodeToString(original)
        val decoded = VeyraNative.json.decodeFromString<BrowserSettings>(encoded)
        assertEquals("Kagi", decoded.activeSearchEngine.name)
        assertEquals(120, decoded.defaultZoomPercent)
        assertEquals(4, decoded.maxConcurrentDownloads)
        assertEquals(22f, decoded.customCornerRadiusDp, 0.01f)
        assertEquals(false, decoded.liquidGlassEnabled)
        assertEquals(false, decoded.autoFaviconsEnabled)
        assertEquals("crystal", decoded.fallbackIconStyle)
        assertTrue(decoded.allSearchEngines.any { it.id == "qwant" })
        assertTrue(decoded.allSearchEngines.any { it.id == "yahoo" })
    }

    @Test
    fun snapshotDecodeHandlesDefaultsSafely() {
        val snap = VeyraNative.decodeSnapshot("{}")
        assertEquals("tab_init", snap.activeTabId)
        assertEquals(1, snap.tabs.size)
        assertEquals(true, snap.settings.adBlockEnabled)
    }

    @Test
    fun snapshotV21ProModelsSerializeAndResolveFocusedTab() {
        val ws = Workspace(id = "ws_school", name = "School", iconName = "School", colorArgb = 0xFF4F8CFF)
        val grp = TabGroup(id = "grp_research", name = "CS Papers", category = "School", colorArgb = 0xFF10B981, workspaceId = "ws_school")
        val primaryTab = BrowserTab(id = "tab_a", title = "Primary", url = "https://example.org", workspaceId = "ws_school", groupId = "grp_research", isPinned = true)
        val secondaryTab = BrowserTab(id = "tab_b", title = "Docs", url = "https://rust-lang.org", workspaceId = "ws_school", isAppMode = true, isDesktopMode = true)
        val ext = BrowserExtension(id = "ext_dark", name = "Dark Reader", author = "Veyra", installed = true, enabled = true, verified = true, hostPattern = "*", allowedHosts = listOf("docs.rs"), latestVersion = "2.5.0")
        val extProf = ExtensionProfile(id = "prof_focus", name = "Focus", enabledExtensionIds = listOf("ext_dark"))
        val extLog = ExtensionExecutionLog(id = 1L, extensionId = "ext_dark", extensionName = "Dark Reader", host = "docs.rs", status = "Applied", message = "OK")
        val favEntry = FaviconEntry(host = "docs.rs", iconUrl = "https://docs.rs/favicon.ico", localPath = "/tmp/docs.png")
        val preset = CustomThemePreset(id = "preset_1", name = "Cyber Mint", primaryArgb = 0xFF22D3EE)
        val reading = ReadingListItem(id = 7L, title = "Rust Async", url = "https://rust-lang.org", isRead = false)
        val note = QuickNote(id = 9L, title = "Note", content = "Check cargo-ndk", pinned = true)
        val dl = DownloadItem(id = 12L, fileName = "veyra.apk", url = "https://veyra.dev/app.apk", mimeType = "application/vnd.android.package-archive", category = "Applications", status = DownloadStatus.PAUSED, speedBps = 204800L, etaSeconds = 15L)
        val cmdAct = CommandActionConfig(id = "reader_mode", title = "Reader Mode", subtitle = "Clean view", category = "page_actions", iconKey = "AutoStories", visible = true, pinned = true, sortOrder = 0)
        val cmdShortcut = CustomCommandShortcut(id = "cmd_1", label = "GitHub", category = "browser_tools", actionType = "open_url", payload = "https://github.com", pinned = true)

        val snap = BrowserSnapshot(
            workspaces = listOf(ws),
            activeWorkspaceId = "ws_school",
            tabGroups = listOf(grp),
            splitScreen = SplitScreenState(enabled = true, secondaryTabId = "tab_b", splitRatio = 0.6f, focusedPane = 1),
            extensions = listOf(ext),
            extensionProfiles = listOf(extProf),
            extensionLogs = listOf(extLog),
            faviconCache = listOf(favEntry),
            customThemes = listOf(preset),
            readingList = listOf(reading),
            quickNotes = listOf(note),
            tabs = listOf(primaryTab, secondaryTab),
            activeTabId = "tab_a",
            downloads = listOf(dl),
            lastCommandCategory = "privacy_security",
            commandActions = listOf(cmdAct),
            customCommandShortcuts = listOf(cmdShortcut)
        )

        val decoded = VeyraNative.decodeSnapshot(VeyraNative.json.encodeToString(snap))
        assertEquals("tab_b", decoded.focusedTab.id)
        assertTrue(decoded.focusedTab.isAppMode)
        assertTrue(decoded.focusedTab.isDesktopMode)
        assertEquals(DownloadStatus.PAUSED, decoded.downloads.first().status)
        assertEquals("Applications", decoded.downloads.first().category)
        assertEquals("CS Papers", decoded.tabGroups.first().name)
        assertEquals("Dark Reader", decoded.extensions.first().name)
        assertTrue(decoded.extensions.first().verified)
        assertEquals("2.5.0", decoded.extensions.first().latestVersion)
        assertEquals("Focus", decoded.extensionProfiles.first().name)
        assertEquals("Applied", decoded.extensionLogs.first().status)
        assertEquals("docs.rs", decoded.faviconCache.first().host)
        assertEquals("Cyber Mint", decoded.customThemes.first().name)
        assertEquals("Rust Async", decoded.readingList.first().title)
        assertTrue(decoded.quickNotes.first().pinned)
        assertEquals("privacy_security", decoded.lastCommandCategory)
        assertEquals("Reader Mode", decoded.commandActions.first().title)
        assertEquals("https://github.com", decoded.customCommandShortcuts.first().payload)
    }

    @Test
    fun readerExtractorParsesArticleJson() {
        val raw = """{"title":"Veyra Rust Core","byline":"Veyra Team","siteName":"veyra.dev","readingTimeMinutes":3,"blocks":[{"type":"p","text":"Rust-first browser architecture."}]}"""
        val parsed = ReaderModeExtractor.parseExtractedJson(raw)
        assertNotNull(parsed)
        assertEquals("Veyra Rust Core", parsed?.title)
        assertEquals(3, parsed?.readingTimeMinutes)
        assertEquals(1, parsed?.blocks?.size)
    }

    @Test
    fun devToolsParsesDomSummaryJson() {
        val raw = """{"title":"Home","url":"https://veyra.dev","nodeCount":120,"scriptCount":4,"styleCount":2,"imageCount":8,"linkCount":15,"htmlPreview":"<html></html>"}"""
        val dom = VeyraWebViewPool.parseDomSummary(raw)
        assertNotNull(dom)
        assertEquals(120, dom?.nodeCount)
        assertEquals(4, dom?.scriptCount)
    }
}
