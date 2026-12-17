package com.veyra.browser.engine

import com.veyra.browser.data.model.ReaderArticle
import com.veyra.browser.data.model.ReaderBlock
import org.json.JSONObject

object ReaderModeExtractor {

    const val CHECK_READABLE_JS = """
        (function() {
            try {
                var article = document.querySelector('article, main, [role="main"]');
                var pCount = (article || document).querySelectorAll('p').length;
                var textLen = ((article || document.body).innerText || '').trim().length;
                return (pCount >= 3 && textLen >= 500) ? 'true' : 'false';
            } catch (e) { return 'false'; }
        })();
    """

    const val EXTRACT_ARTICLE_JS = """
        (function() {
            try {
                var root = document.querySelector('article') ||
                           document.querySelector('main') ||
                           document.querySelector('[role="main"]') ||
                           document.body;
                var title = document.title || '';
                var h1 = root.querySelector('h1');
                if (h1 && h1.innerText && h1.innerText.trim().length > 4) {
                    title = h1.innerText.trim();
                }
                var authorMeta = document.querySelector('meta[name="author"], meta[property="article:author"]');
                var byline = authorMeta ? (authorMeta.getAttribute('content') || '') : '';
                var siteMeta = document.querySelector('meta[property="og:site_name"]');
                var siteName = siteMeta ? (siteMeta.getAttribute('content') || location.hostname) : location.hostname;

                var blocks = [];
                var wordCount = 0;
                var nodes = root.querySelectorAll('h1, h2, h3, p, blockquote, pre, li');
                var seen = new Set();
                for (var i = 0; i < nodes.length; i++) {
                    var el = nodes[i];
                    if (el.closest('nav, header, footer, aside, .sidebar, .menu, .comments, .ad, [role="navigation"]')) continue;
                    var text = (el.innerText || '').replace(/\s+/g, ' ').trim();
                    if (text.length < 20 && !el.tagName.startsWith('H')) continue;
                    if (seen.has(text)) continue;
                    seen.add(text);
                    var tag = el.tagName.toLowerCase();
                    var type = (tag === 'h1' || tag === 'h2' || tag === 'h3') ? tag :
                               (tag === 'blockquote') ? 'blockquote' :
                               (tag === 'pre') ? 'code' :
                               (tag === 'li') ? 'li' : 'p';
                    blocks.push({ type: type, text: text });
                    wordCount += text.split(/\s+/).length;
                    if (blocks.length >= 250) break;
                }
                var mins = Math.max(1, Math.round(wordCount / 200));
                return JSON.stringify({
                    title: title,
                    byline: byline,
                    siteName: siteName,
                    readingTimeMinutes: mins,
                    blocks: blocks
                });
            } catch (e) {
                return JSON.stringify({ error: String(e) });
            }
        })();
    """

    fun parseExtractedJson(rawJsResult: String?): ReaderArticle? {
        if (rawJsResult.isNullOrBlank() || rawJsResult == "null") return null
        return runCatching {
            val unquoted = if (rawJsResult.startsWith("\"")) {
                JSONObject("{\"v\":$rawJsResult}").getString("v")
            } else {
                rawJsResult
            }
            val obj = JSONObject(unquoted)
            if (obj.has("error")) return null
            val blocksArr = obj.optJSONArray("blocks") ?: return null
            val blocks = mutableListOf<ReaderBlock>()
            for (i in 0 until blocksArr.length()) {
                val b = blocksArr.getJSONObject(i)
                val text = b.optString("text").trim()
                if (text.isNotEmpty()) {
                    blocks.add(ReaderBlock(type = b.optString("type", "p"), text = text))
                }
            }
            if (blocks.isEmpty()) return null
            ReaderArticle(
                title = obj.optString("title", "Reader View"),
                byline = obj.optString("byline", ""),
                siteName = obj.optString("siteName", ""),
                readingTimeMinutes = obj.optInt("readingTimeMinutes", 1).coerceAtLeast(1),
                blocks = blocks
            )
        }.getOrNull()
    }
}
