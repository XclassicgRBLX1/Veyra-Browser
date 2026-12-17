package com.veyra.browser

import com.veyra.browser.data.model.SearchEngine
import com.veyra.browser.engine.UrlAndSearchUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlAndSearchUtilsTest {

    private val ddg = SearchEngine.BUILT_IN.first { it.id == "duckduckgo" }

    @Test
    fun resolvesDomainWithHttpsUpgrade() {
        val url = UrlAndSearchUtils.resolveInputToUrl("example.com/docs", ddg, httpsFirst = true)
        assertEquals("https://example.com/docs", url)
    }

    @Test
    fun upgradesHttpToHttpsForPublicDomains() {
        val url = UrlAndSearchUtils.resolveInputToUrl("http://wikipedia.org", ddg, httpsFirst = true)
        assertEquals("https://wikipedia.org", url)
    }

    @Test
    fun keepsLocalhostAndIpAsHttp() {
        assertEquals("http://localhost:3000", UrlAndSearchUtils.resolveInputToUrl("localhost:3000", ddg, httpsFirst = true))
        assertEquals("http://192.168.1.5:8080", UrlAndSearchUtils.resolveInputToUrl("http://192.168.1.5:8080", ddg, httpsFirst = true))
    }

    @Test
    fun resolvesPlainTextToSearchQuery() {
        val url = UrlAndSearchUtils.resolveInputToUrl("liquid glass browser", ddg, httpsFirst = true)
        assertEquals("https://duckduckgo.com/?q=liquid+glass+browser", url)
    }

    @Test
    fun extractsHostAndOriginCorrectly() {
        assertEquals("developer.mozilla.org", UrlAndSearchUtils.extractHost("https://developer.mozilla.org/en-US/"))
        assertEquals("https://github.com", UrlAndSearchUtils.extractOrigin("https://github.com/XclassicgRBLX1/Veyra-Browser"))
        assertTrue(UrlAndSearchUtils.isSecureUrl("https://github.com"))
        assertFalse(UrlAndSearchUtils.isSecureUrl("http://localhost:8080"))
    }

    @Test
    fun parsesOpenSearchAndDuckDuckGoSuggestions() {
        val googleStyle = """["veyra",["veyra browser","veyra apk"]]"""
        assertEquals(listOf("veyra browser", "veyra apk"), UrlAndSearchUtils.parseSuggestionsResponse(googleStyle))

        val ddgStyle = """[{"phrase":"kotlin compose"},{"phrase":"android webview"}]"""
        assertEquals(listOf("kotlin compose", "android webview"), UrlAndSearchUtils.parseSuggestionsResponse(ddgStyle))
    }
}
