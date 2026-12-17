package com.veyra.browser.engine

import com.veyra.browser.data.model.DevToolsConsoleEntry
import com.veyra.browser.data.model.DevToolsDomSummary
import com.veyra.browser.data.model.DevToolsNetworkEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicLong

class DevToolsBridge {
    private val idGen = AtomicLong(1L)

    private val _consoleLogs = MutableStateFlow<List<DevToolsConsoleEntry>>(emptyList())
    val consoleLogs: StateFlow<List<DevToolsConsoleEntry>> = _consoleLogs.asStateFlow()

    private val _networkLogs = MutableStateFlow<List<DevToolsNetworkEntry>>(emptyList())
    val networkLogs: StateFlow<List<DevToolsNetworkEntry>> = _networkLogs.asStateFlow()

    fun logConsole(level: String, message: String, source: String, line: Int) {
        val entry = DevToolsConsoleEntry(
            id = idGen.getAndIncrement(),
            level = level,
            message = message,
            source = source,
            line = line,
            timestamp = System.currentTimeMillis()
        )
        _consoleLogs.value = (listOf(entry) + _consoleLogs.value).take(200)
    }

    fun logNetwork(url: String, method: String, resourceType: String, blocked: Boolean) {
        val entry = DevToolsNetworkEntry(
            id = idGen.getAndIncrement(),
            url = url,
            method = method,
            resourceType = resourceType,
            blocked = blocked,
            timestamp = System.currentTimeMillis()
        )
        _networkLogs.value = (listOf(entry) + _networkLogs.value).take(250)
    }

    fun clearConsole() {
        _consoleLogs.value = emptyList()
    }

    fun clearNetwork() {
        _networkLogs.value = emptyList()
    }

    companion object {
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
                } catch (e) {
                    return JSON.stringify({ error: String(e) });
                }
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
                    return JSON.stringify({
                        cookies: document.cookie || '',
                        localStorage: ls,
                        sessionStorageCount: sessionStorage.length
                    }, null, 2);
                } catch (e) {
                    return JSON.stringify({ error: String(e) });
                }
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
