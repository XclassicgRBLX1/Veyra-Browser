package com.veyra.browser.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.veyra.browser.rust.FaviconEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

class FaviconCacheManager(context: Context) {

    private val cacheDir = File(context.filesDir, "veyra_favicons").apply { mkdirs() }
    private val memoryCache = object : LruCache<String, Bitmap>(84) {}
    private val inFlight = ConcurrentHashMap.newKeySet<String>()

    fun getMemoryBitmap(host: String): Bitmap? {
        val clean = host.trim().lowercase()
        if (clean.isBlank()) return null
        return memoryCache.get(clean)?.takeIf { !it.isRecycled }
    }

    fun getDiskOrMemoryBitmap(host: String): Bitmap? {
        val clean = host.trim().lowercase()
        if (clean.isBlank()) return null
        getMemoryBitmap(clean)?.let { return it }
        val file = fileForHost(clean)
        if (!file.exists()) return null
        val bmp = runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull() ?: return null
        memoryCache.put(clean, bmp)
        return bmp
    }

    fun saveReceivedBitmap(host: String, bitmap: Bitmap): String? {
        val clean = host.trim().lowercase()
        if (clean.isBlank() || bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return null
        val scaled = runCatching {
            if (bitmap.width > 128 || bitmap.height > 128) {
                Bitmap.createScaledBitmap(bitmap, 128, 128, true)
            } else bitmap
        }.getOrNull() ?: return null

        memoryCache.put(clean, scaled)
        val outFile = fileForHost(clean)
        val ok = runCatching {
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            true
        }.getOrDefault(false)
        return if (ok) outFile.absolutePath else null
    }

    suspend fun fetchAndCacheIcon(
        host: String,
        candidateUrl: String,
        existingEntry: FaviconEntry?,
        ttlHours: Int
    ): String? = withContext(Dispatchers.IO) {
        val clean = host.trim().lowercase()
        if (clean.isBlank() || !isSafeHttpUrl(candidateUrl)) return@withContext null

        val ttlMs = ttlHours.coerceAtLeast(1).toLong() * 3_600_000L
        val isFresh = existingEntry != null &&
            existingEntry.updatedAtMs > 0L &&
            (System.currentTimeMillis() - existingEntry.updatedAtMs) < ttlMs &&
            existingEntry.localPath?.let { File(it).exists() } == true
        if (isFresh) return@withContext existingEntry?.localPath

        if (!inFlight.add(clean)) return@withContext null
        try {
            val url = URL(candidateUrl)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 4500
                readTimeout = 4500
                instanceFollowRedirects = true
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Mozilla/5.0 (Android) VeyraBrowser/2.2")
            }
            val code = conn.responseCode
            val contentType = (conn.contentType ?: "").lowercase()
            if (code !in 200..299 || (!contentType.contains("image") && !contentType.contains("icon") && !contentType.contains("octet-stream"))) {
                conn.disconnect()
                return@withContext null
            }
            val bytes = conn.inputStream.use { input ->
                val buffer = ByteArray(262_144) // 256 KB max safety cap
                var total = 0
                while (total < buffer.size) {
                    val r = input.read(buffer, total, buffer.size - total)
                    if (r <= 0) break
                    total += r
                }
                buffer.copyOf(total)
            }
            conn.disconnect()
            if (bytes.isEmpty()) return@withContext null

            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
            saveReceivedBitmap(clean, bmp)
        } catch (_: Throwable) {
            null
        } finally {
            inFlight.remove(clean)
        }
    }

    fun clearDiskAndMemory(keepCustomPaths: Set<String> = emptySet()) {
        memoryCache.evictAll()
        cacheDir.listFiles()?.forEach { f ->
            if (f.absolutePath !in keepCustomPaths) {
                runCatching { f.delete() }
            }
        }
    }

    fun saveCustomIconFromStream(key: String, bytes: ByteArray): String? {
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        return saveReceivedBitmap("engine_$key", bmp)
    }

    private fun fileForHost(host: String): File {
        val hash = MessageDigest.getInstance("SHA-256")
            .digest(host.toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(32)
        return File(cacheDir, "$hash.png")
    }

    private fun isSafeHttpUrl(raw: String): Boolean {
        val l = raw.trim().lowercase()
        return (l.startsWith("https://") || l.startsWith("http://")) && !l.contains("@")
    }
}
