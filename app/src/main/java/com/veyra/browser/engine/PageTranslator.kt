package com.veyra.browser.engine

import android.webkit.WebView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

data class TranslateLanguage(
    val code: String,
    val name: String
)

object PageTranslator {

    val SUPPORTED_LANGUAGES = listOf(
        TranslateLanguage("en", "English"),
        TranslateLanguage("es", "Spanish"),
        TranslateLanguage("fr", "French"),
        TranslateLanguage("de", "German"),
        TranslateLanguage("pt", "Portuguese"),
        TranslateLanguage("it", "Italian"),
        TranslateLanguage("ja", "Japanese"),
        TranslateLanguage("ko", "Korean"),
        TranslateLanguage("zh-CN", "Chinese (Simplified)"),
        TranslateLanguage("ar", "Arabic"),
        TranslateLanguage("hi", "Hindi"),
        TranslateLanguage("ru", "Russian"),
        TranslateLanguage("tr", "Turkish"),
        TranslateLanguage("id", "Indonesian")
    )

    private const val COLLECT_TEXT_NODES_JS = """
        (function() {
            if (!window.__veyraOriginalNodes) {
                window.__veyraOriginalNodes = [];
                var walker = document.createTreeWalker(
                    document.body,
                    NodeFilter.SHOW_TEXT,
                    {
                        acceptNode: function(node) {
                            var parent = node.parentElement;
                            if (!parent) return NodeFilter.FILTER_REJECT;
                            var tag = parent.tagName;
                            if (tag === 'SCRIPT' || tag === 'STYLE' || tag === 'NOSCRIPT' || tag === 'CODE' || tag === 'PRE') {
                                return NodeFilter.FILTER_REJECT;
                            }
                            var t = node.nodeValue.trim();
                            if (t.length < 2) return NodeFilter.FILTER_REJECT;
                            return NodeFilter.FILTER_ACCEPT;
                        }
                    }
                );
                var n;
                while ((n = walker.nextNode()) && window.__veyraOriginalNodes.length < 180) {
                    window.__veyraOriginalNodes.push({ node: n, original: n.nodeValue });
                }
            }
            return JSON.stringify(window.__veyraOriginalNodes.map(function(item) {
                return item.original;
            }));
        })();
    """

    const val RESTORE_ORIGINAL_JS = """
        (function() {
            if (window.__veyraOriginalNodes) {
                window.__veyraOriginalNodes.forEach(function(item) {
                    if (item.node) item.node.nodeValue = item.original;
                });
            }
        })();
    """

    suspend fun translateActivePage(webView: WebView, targetLang: String): Boolean {
        val rawNodes = suspendCoroutine<String?> { cont ->
            webView.post {
                webView.evaluateJavascript(COLLECT_TEXT_NODES_JS) { result ->
                    cont.resume(result)
                }
            }
        } ?: return false

        val texts = parseNodeTextList(rawNodes)
        if (texts.isEmpty()) return false

        val translated = translateBatch(texts, targetLang) ?: return false
        val payload = JSONArray(translated).toString()

        withContext(Dispatchers.Main) {
            val applyJs = """
                (function() {
                    var list = $payload;
                    if (!window.__veyraOriginalNodes) return;
                    for (var i = 0; i < window.__veyraOriginalNodes.length && i < list.length; i++) {
                        if (list[i] && window.__veyraOriginalNodes[i].node) {
                            window.__veyraOriginalNodes[i].node.nodeValue = list[i];
                        }
                    }
                })();
            """.trimIndent()
            webView.evaluateJavascript(applyJs, null)
        }
        return true
    }

    private fun parseNodeTextList(rawJsResult: String): List<String> {
        return runCatching {
            val unquoted = if (rawJsResult.startsWith("\"")) {
                JSONObject("{\"v\":$rawJsResult}").getString("v")
            } else {
                rawJsResult
            }
            val arr = JSONArray(unquoted)
            (0 until arr.length()).map { arr.getString(it) }
        }.getOrDefault(emptyList())
    }

    private suspend fun translateBatch(texts: List<String>, targetLang: String): List<String>? =
        withContext(Dispatchers.IO) {
            val delimiter = "\n|||VEYRA|||\n"
            val result = MutableList(texts.size) { texts[it] }
            // Chunk into batches of ~30 strings to keep URL length safe
            var offset = 0
            while (offset < texts.size) {
                val end = minOf(offset + 30, texts.size)
                val slice = texts.subList(offset, end)
                val joined = slice.joinToString(delimiter)
                val translatedJoined = requestTranslate(joined, targetLang) ?: return@withContext null
                val parts = translatedJoined.split(Regex("""\s*\|\|\|\s*VEYRA\s*\|\|\|\s*"""))
                for (i in slice.indices) {
                    if (i < parts.size && parts[i].isNotBlank()) {
                        result[offset + i] = parts[i].trim()
                    }
                }
                offset = end
            }
            result
        }

    private fun requestTranslate(text: String, targetLang: String): String? {
        return runCatching {
            val encoded = URLEncoder.encode(text, "UTF-8")
            val url = URL("https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=$targetLang&dt=t&q=$encoded")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val outer = JSONArray(body)
            val sentences = outer.getJSONArray(0)
            val sb = StringBuilder()
            for (i in 0 until sentences.length()) {
                val seg = sentences.optJSONArray(i)?.optString(0) ?: ""
                sb.append(seg)
            }
            sb.toString()
        }.getOrNull()
    }
}
