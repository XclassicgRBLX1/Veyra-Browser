package com.veyra.browser

import com.veyra.browser.data.model.BrowserSettings
import com.veyra.browser.data.model.SearchEngine
import com.veyra.browser.engine.DevToolsBridge
import com.veyra.browser.engine.ReaderModeExtractor
import com.veyra.browser.engine.SafeBrowsingGuard
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityAndParserTest {

    @Test
    fun safeBrowsingDetectsDangerousSchemesAndUrls() {
        assertTrue(SafeBrowsingGuard.assessUrl("javascript:alert(1)").isDangerous)
        assertTrue(SafeBrowsingGuard.assessUrl("https://testsafebrowsing.appspot.com/s/malware.html").isDangerous)
        assertTrue(SafeBrowsingGuard.assessUrl("https://bank.com@evil-site.example/login").isDangerous)
        assertFalse(SafeBrowsingGuard.assessUrl("https://developer.android.com").isDangerous)
    }

    @Test
    fun safeBrowsingFlagsDangerousDownloadExtensions() {
        assertTrue(SafeBrowsingGuard.isDangerousFileName("installer.apk"))
        assertTrue(SafeBrowsingGuard.isDangerousFileName("payload.EXE"))
        assertFalse(SafeBrowsingGuard.isDangerousFileName("report.pdf"))
        assertFalse(SafeBrowsingGuard.isDangerousFileName("wallpaper.png"))
    }

    @Test
    fun readerExtractorParsesArticleJson() {
        val raw = """{"title":"Veyra Architecture","byline":"Veyra Team","siteName":"veyra.dev","readingTimeMinutes":3,"blocks":[{"type":"p","text":"Liquid glass browser engineering details."}]}"""
        val parsed = ReaderModeExtractor.parseExtractedJson(raw)
        assertNotNull(parsed)
        assertEquals("Veyra Architecture", parsed?.title)
        assertEquals(3, parsed?.readingTimeMinutes)
        assertEquals(1, parsed?.blocks?.size)
    }

    @Test
    fun devToolsParsesDomSummaryJson() {
        val raw = """{"title":"Home","url":"https://veyra.dev","nodeCount":120,"scriptCount":4,"styleCount":2,"imageCount":8,"linkCount":15,"htmlPreview":"<html></html>"}"""
        val dom = DevToolsBridge.parseDomSummary(raw)
        assertNotNull(dom)
        assertEquals(120, dom?.nodeCount)
        assertEquals(4, dom?.scriptCount)
    }

    @Test
    fun settingsSerializationRoundtripWorks() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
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
        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<BrowserSettings>(encoded)
        assertEquals("Kagi", decoded.activeSearchEngine.name)
        assertEquals(120, decoded.defaultZoomPercent)
    }
}
