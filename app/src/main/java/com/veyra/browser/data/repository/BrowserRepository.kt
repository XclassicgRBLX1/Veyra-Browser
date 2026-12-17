package com.veyra.browser.data.repository

import android.content.Context
import com.veyra.browser.data.local.BookmarkEntity
import com.veyra.browser.data.local.DownloadEntity
import com.veyra.browser.data.local.HistoryEntity
import com.veyra.browser.data.local.ShortcutEntity
import com.veyra.browser.data.local.SitePermissionEntity
import com.veyra.browser.data.local.VeyraDatabase
import com.veyra.browser.data.model.DownloadStatus
import com.veyra.browser.data.model.WeatherData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class BrowserRepository(
    context: Context,
    private val db: VeyraDatabase = VeyraDatabase.getInstance(context)
) {
    private val bookmarkDao = db.bookmarkDao()
    private val historyDao = db.historyDao()
    private val downloadDao = db.downloadDao()
    private val permissionDao = db.sitePermissionDao()
    private val shortcutDao = db.shortcutDao()

    val bookmarks: Flow<List<BookmarkEntity>> = bookmarkDao.observeAll()
    val history: Flow<List<HistoryEntity>> = historyDao.observeAll()
    val frequentlyVisited: Flow<List<HistoryEntity>> = historyDao.observeFrequentlyVisited(8)
    val recentlyVisited: Flow<List<HistoryEntity>> = historyDao.observeRecentlyVisited(8)
    val downloads: Flow<List<DownloadEntity>> = downloadDao.observeAll()
    val sitePermissions: Flow<List<SitePermissionEntity>> = permissionDao.observeAll()
    val shortcuts: Flow<List<ShortcutEntity>> = shortcutDao.observeAll()

    fun observeIsBookmarked(url: String): Flow<Boolean> = bookmarkDao.observeIsBookmarked(url)

    fun observeSitePermission(origin: String): Flow<SitePermissionEntity?> =
        permissionDao.observeByOrigin(origin)

    suspend fun ensureDefaultShortcuts() = withContext(Dispatchers.IO) {
        if (shortcutDao.count() == 0) {
            val defaults = listOf(
                ShortcutEntity(title = "Wikipedia", url = "https://www.wikipedia.org", colorHex = 0xFF818CF8, sortOrder = 0),
                ShortcutEntity(title = "GitHub", url = "https://github.com", colorHex = 0xFFD95BFF, sortOrder = 1),
                ShortcutEntity(title = "YouTube", url = "https://m.youtube.com", colorHex = 0xFFFF4D6D, sortOrder = 2),
                ShortcutEntity(title = "DuckDuckGo", url = "https://duckduckgo.com", colorHex = 0xFFFF9F43, sortOrder = 3),
                ShortcutEntity(title = "Hacker News", url = "https://news.ycombinator.com", colorHex = 0xFFFF7849, sortOrder = 4),
                ShortcutEntity(title = "MDN Web", url = "https://developer.mozilla.org", colorHex = 0xFF38E4FF, sortOrder = 5)
            )
            defaults.forEach { shortcutDao.insert(it) }
        }
    }

    suspend fun toggleBookmark(title: String, url: String, folder: String = "General"): Boolean =
        withContext(Dispatchers.IO) {
            if (url.isBlank()) return@withContext false
            val existing = bookmarkDao.findByUrl(url)
            if (existing != null) {
                bookmarkDao.delete(existing)
                false
            } else {
                bookmarkDao.insert(
                    BookmarkEntity(
                        title = title.ifBlank { url },
                        url = url,
                        folder = folder
                    )
                )
                true
            }
        }

    suspend fun addBookmark(title: String, url: String, folder: String = "General") =
        withContext(Dispatchers.IO) {
            if (url.isNotBlank()) {
                bookmarkDao.insert(BookmarkEntity(title = title.ifBlank { url }, url = url, folder = folder))
            }
        }

    suspend fun updateBookmark(bookmark: BookmarkEntity) = withContext(Dispatchers.IO) {
        bookmarkDao.update(bookmark)
    }

    suspend fun deleteBookmark(bookmark: BookmarkEntity) = withContext(Dispatchers.IO) {
        bookmarkDao.delete(bookmark)
    }

    suspend fun exportBookmarksHtml(bookmarks: List<BookmarkEntity>): String {
        val sb = StringBuilder()
        sb.append("<!DOCTYPE NETSCAPE-Bookmark-file-1>\n")
        sb.append("<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">\n")
        sb.append("<TITLE>VEYRA Browser Bookmarks</TITLE>\n<H1>VEYRA Browser Bookmarks</H1>\n<DL><p>\n")
        bookmarks.groupBy { it.folder }.forEach { (folder, items) ->
            sb.append("    <DT><H3>${escapeHtml(folder)}</H3>\n    <DL><p>\n")
            items.forEach { item ->
                sb.append("        <DT><A HREF=\"${escapeHtml(item.url)}\" ADD_DATE=\"${item.createdAt / 1000}\">${escapeHtml(item.title)}</A>\n")
            }
            sb.append("    </DL><p>\n")
        }
        sb.append("</DL><p>\n")
        return sb.toString()
    }

    suspend fun importBookmarksHtml(html: String): Int = withContext(Dispatchers.IO) {
        val regex = Regex("""<A\s+[^>]*HREF="([^"]+)"[^>]*>(.*?)</A>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        var count = 0
        regex.findAll(html).forEach { match ->
            val url = match.groupValues[1].trim()
            val title = match.groupValues[2].replace(Regex("<[^>]+>"), "").trim()
            if (url.startsWith("http://") || url.startsWith("https://")) {
                if (bookmarkDao.findByUrl(url) == null) {
                    bookmarkDao.insert(BookmarkEntity(title = title.ifBlank { url }, url = url, folder = "Imported"))
                    count++
                }
            }
        }
        count
    }

    suspend fun recordVisit(title: String, url: String) = withContext(Dispatchers.IO) {
        if (url.isBlank() || url.startsWith("about:") || url.startsWith("data:")) return@withContext
        val existing = historyDao.findByUrl(url)
        val now = System.currentTimeMillis()
        if (existing != null) {
            historyDao.update(
                existing.copy(
                    title = title.ifBlank { existing.title },
                    visitCount = existing.visitCount + 1,
                    lastVisitedAt = now
                )
            )
        } else {
            historyDao.insert(
                HistoryEntity(
                    title = title.ifBlank { url },
                    url = url,
                    visitCount = 1,
                    lastVisitedAt = now
                )
            )
        }
    }

    suspend fun searchHistory(query: String): List<HistoryEntity> = withContext(Dispatchers.IO) {
        if (query.isBlank()) emptyList() else historyDao.search(query, 8)
    }

    suspend fun deleteHistoryItem(entry: HistoryEntity) = withContext(Dispatchers.IO) {
        historyDao.delete(entry)
    }

    suspend fun clearHistorySince(sinceMs: Long) = withContext(Dispatchers.IO) {
        if (sinceMs <= 0L) historyDao.clearAll() else historyDao.deleteSince(sinceMs)
    }

    suspend fun getOrDefaultSitePermission(origin: String): SitePermissionEntity =
        withContext(Dispatchers.IO) {
            permissionDao.getByOrigin(origin) ?: SitePermissionEntity(origin = origin)
        }

    suspend fun upsertSitePermission(permission: SitePermissionEntity) = withContext(Dispatchers.IO) {
        permissionDao.upsert(permission.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteSitePermission(permission: SitePermissionEntity) = withContext(Dispatchers.IO) {
        permissionDao.delete(permission)
    }

    suspend fun addShortcut(title: String, url: String, colorHex: Long) = withContext(Dispatchers.IO) {
        val normalized = if (url.contains("://")) url else "https://$url"
        shortcutDao.insert(ShortcutEntity(title = title.ifBlank { normalized }, url = normalized, colorHex = colorHex))
    }

    suspend fun deleteShortcut(shortcut: ShortcutEntity) = withContext(Dispatchers.IO) {
        shortcutDao.delete(shortcut)
    }

    suspend fun insertDownload(entity: DownloadEntity): Long = withContext(Dispatchers.IO) {
        downloadDao.insert(entity)
    }

    suspend fun updateDownload(entity: DownloadEntity) = withContext(Dispatchers.IO) {
        downloadDao.update(entity)
    }

    suspend fun deleteDownload(entity: DownloadEntity) = withContext(Dispatchers.IO) {
        downloadDao.delete(entity)
    }

    suspend fun clearDownloads() = withContext(Dispatchers.IO) {
        downloadDao.clearAll()
    }

    suspend fun updateDownloadBySystemId(
        systemId: Long,
        status: DownloadStatus,
        downloadedBytes: Long,
        totalBytes: Long,
        localUri: String?
    ) = withContext(Dispatchers.IO) {
        val existing = downloadDao.getBySystemId(systemId) ?: return@withContext
        downloadDao.update(
            existing.copy(
                status = status,
                downloadedBytes = downloadedBytes,
                totalBytes = if (totalBytes > 0) totalBytes else existing.totalBytes,
                localUri = localUri ?: existing.localUri
            )
        )
    }

    suspend fun fetchWeather(city: String): WeatherData? = withContext(Dispatchers.IO) {
        if (city.isBlank()) return@withContext null
        runCatching {
            val encoded = URLEncoder.encode(city.trim(), "UTF-8")
            val geoUrl = URL("https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json")
            val geoConn = (geoUrl.openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
            }
            val geoJson = geoConn.inputStream.bufferedReader().use { it.readText() }
            geoConn.disconnect()

            val results = JSONObject(geoJson).optJSONArray("results") ?: return@withContext null
            if (results.length() == 0) return@withContext null
            val first = results.getJSONObject(0)
            val lat = first.getDouble("latitude")
            val lon = first.getDouble("longitude")
            val resolvedName = first.optString("name", city)

            val weatherUrl = URL("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code&timezone=auto")
            val wConn = (weatherUrl.openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
            }
            val wJson = wConn.inputStream.bufferedReader().use { it.readText() }
            wConn.disconnect()

            val current = JSONObject(wJson).getJSONObject("current")
            val temp = current.getDouble("temperature_2m")
            val code = current.optInt("weather_code", 0)
            val (cond, sym) = mapWmoCode(code)
            WeatherData(
                city = resolvedName,
                temperatureC = temp,
                condition = cond,
                iconSymbol = sym,
                updatedAt = System.currentTimeMillis()
            )
        }.getOrNull()
    }

    private fun mapWmoCode(code: Int): Pair<String, String> = when (code) {
        0 -> "Clear" to "☀"
        1, 2 -> "Partly Cloudy" to "⛅"
        3 -> "Overcast" to "☁"
        45, 48 -> "Fog" to "🌫"
        51, 53, 55, 61, 63, 65, 80, 81, 82 -> "Rain" to "🌧"
        71, 73, 75, 77, 85, 86 -> "Snow" to "❄"
        95, 96, 99 -> "Storm" to "⚡"
        else -> "Fair" to "✦"
    }

    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
