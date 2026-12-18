package com.veyra.browser

import com.veyra.browser.engine.ReaderModeExtractor
import com.veyra.browser.engine.VeyraWebViewPool
import com.veyra.browser.rust.BrowserSettings
import com.veyra.browser.rust.BrowserSnapshot
import com.veyra.browser.rust.SearchEngine
import com.veyra.browser.rust.VeyraNative
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
            defaultZoomPercent = 120
        )
        val encoded = VeyraNative.json.encodeToString(original)
        val decoded = VeyraNative.json.decodeFromString<BrowserSettings>(encoded)
        assertEquals("Kagi", decoded.activeSearchEngine.name)
        assertEquals(120, decoded.defaultZoomPercent)
    }

    @Test
    fun snapshotDecodeHandlesDefaultsSafely() {
        val snap = VeyraNative.decodeSnapshot("{}")
        assertEquals("tab_init", snap.activeTabId)
        assertEquals(1, snap.tabs.size)
        assertEquals(true, snap.settings.adBlockEnabled)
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
