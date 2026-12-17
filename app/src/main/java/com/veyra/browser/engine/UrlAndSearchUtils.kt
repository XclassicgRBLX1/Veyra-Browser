package com.veyra.browser.engine

import com.veyra.browser.data.model.SearchEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder

object UrlAndSearchUtils {

    private val IP_REGEX = Regex("""^(\d{1,3}\.){3}\d{1,3}(:\d+)?(/.*)?$""")
    private val DOMAIN_REGEX = Regex("""^[a-zA-Z0-9-]+(\.[a-zA-Z0-9-]+)+(:\d+)?(/.*)?$""")

    fun resolveInputToUrl(
        input: String,
        searchEngine: SearchEngine,
        httpsFirst: Boolean = true
    ): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return ""

        if (trimmed.equals("about:blank", ignoreCase = true)) {
            return "about:blank"
        }

        // Explicit scheme
        if (trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("file://", ignoreCase = true) ||
            trimmed.startsWith("data:", ignoreCase = true)
        ) {
            return if (httpsFirst && trimmed.startsWith("http://", ignoreCase = true) && !isLocalAddress(trimmed)) {
                "https://" + trimmed.substring(7)
            } else {
                trimmed
            }
        }

        // Localhost or IP
        if (trimmed.startsWith("localhost", ignoreCase = true) || IP_REGEX.matches(trimmed)) {
            return "http://$trimmed"
        }

        // Looks like a domain (no spaces, has TLD)
        if (!trimmed.contains(" ") && DOMAIN_REGEX.matches(trimmed)) {
            val scheme = if (httpsFirst) "https" else "http"
            return "$scheme://$trimmed"
        }

        // Otherwise treat as search query
        return searchEngine.buildSearchUrl(trimmed)
    }

    fun isLocalAddress(url: String): Boolean {
        val host = extractHost(url)
        return host == "localhost" ||
            host.startsWith("127.") ||
            host.startsWith("192.168.") ||
            host.startsWith("10.") ||
            host == "::1"
    }

    fun extractHost(url: String): String {
        if (url.isBlank()) return ""
        return runCatching {
            val normalized = if (url.contains("://")) url else "https://$url"
            (URI(normalized).host ?: "").lowercase()
        }.getOrDefault("")
    }

    fun extractOrigin(url: String): String {
        if (url.isBlank()) return ""
        return runCatching {
            val parsed = URI(url)
            val scheme = parsed.scheme ?: "https"
            val host = parsed.host ?: return ""
            val port = if (parsed.port != -1) ":${parsed.port}" else ""
            "$scheme://$host$port"
        }.getOrDefault("")
    }

    fun formatDisplayHost(url: String): String {
        val host = extractHost(url).removePrefix("www.")
        return host.ifBlank { url }
    }

    fun isSecureUrl(url: String): Boolean = url.startsWith("https://", ignoreCase = true)

    suspend fun fetchSuggestions(
        query: String,
        engine: SearchEngine
    ): List<String> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext emptyList()
        val template = engine.suggestUrlTemplate ?: return@withContext emptyList()
        runCatching {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val endpoint = template.replace("%s", encoded)
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = 2500
                readTimeout = 2500
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            parseSuggestionsResponse(body)
        }.getOrDefault(emptyList())
    }

    fun parseSuggestionsResponse(body: String): List<String> {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return emptyList()
        // OpenSearch format: ["query", ["s1", "s2", ...]]
        if (trimmed.startsWith("[")) {
            val root = JSONArray(trimmed)
            if (root.length() >= 2 && root.optJSONArray(1) != null) {
                val arr = root.getJSONArray(1)
                return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }.take(6)
            }
            // DuckDuckGo format: [{"phrase": "..."}, ...]
            val out = mutableListOf<String>()
            for (i in 0 until root.length()) {
                val obj = root.optJSONObject(i)
                val phrase = obj?.optString("phrase")
                if (!phrase.isNullOrBlank()) out.add(phrase)
            }
            return out.take(6)
        }
        return emptyList()
    }
}
