package com.veyra.browser.engine

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.CookieManager
import android.webkit.URLUtil
import androidx.core.content.FileProvider
import com.veyra.browser.rust.DownloadItem
import com.veyra.browser.rust.DownloadStatus
import com.veyra.browser.rust.VeyraNative
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

class VeyraDownloadManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onDownloadAdded: (id: Long, fileName: String, url: String, mimeType: String, localPath: String) -> Unit,
    private val onDownloadProgress: (
        id: Long,
        status: DownloadStatus,
        downloaded: Long,
        total: Long,
        speedBps: Long,
        etaSeconds: Long,
        localPath: String?,
        localUri: String?
    ) -> Unit
) {
    private val activeControl = ConcurrentHashMap<Long, DownloadTaskControl>()
    private var queueSemaphore = Semaphore(2)
    private val downloadDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir, "VEYRA")
        .apply { mkdirs() }

    private class DownloadTaskControl {
        val paused = AtomicBoolean(false)
        val cancelled = AtomicBoolean(false)
        var job: Job? = null
    }

    fun updateConcurrency(maxConcurrent: Int) {
        queueSemaphore = Semaphore(maxConcurrent.coerceIn(1, 5))
    }

    fun enqueueDownload(
        url: String,
        userAgent: String = "Mozilla/5.0",
        contentDisposition: String? = null,
        mimeType: String? = null,
        isPrivate: Boolean = false
    ): Long {
        val id = VeyraNative.allocateDownloadId()
        val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
            .ifBlank { "veyra_file_$id" }
        val resolvedMime = mimeType?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
        val destFile = uniqueFile(downloadDir, fileName)

        onDownloadAdded(id, destFile.name, url, resolvedMime, destFile.absolutePath)
        startDownloadTask(id, url, destFile, resolvedMime, userAgent, isPrivate)
        return id
    }

    fun pauseDownload(item: DownloadItem) {
        activeControl[item.id]?.paused?.set(true)
        onDownloadProgress(item.id, DownloadStatus.PAUSED, item.downloadedBytes, item.totalBytes, 0L, -1L, item.localPath, item.localUri)
    }

    fun resumeDownload(item: DownloadItem) {
        val path = item.localPath ?: File(downloadDir, item.fileName).absolutePath
        val file = File(path)
        startDownloadTask(item.id, item.url, file, item.mimeType, "Mozilla/5.0", false)
    }

    fun cancelDownload(item: DownloadItem) {
        activeControl[item.id]?.let { ctrl ->
            ctrl.cancelled.set(true)
            ctrl.job?.cancel()
        }
        item.localPath?.let { runCatching { File(it).delete() } }
        onDownloadProgress(item.id, DownloadStatus.CANCELLED, 0L, item.totalBytes, 0L, -1L, item.localPath, null)
    }

    private fun startDownloadTask(
        id: Long,
        url: String,
        destFile: File,
        mimeType: String,
        userAgent: String,
        isPrivate: Boolean
    ) {
        activeControl[id]?.job?.cancel()
        val ctrl = DownloadTaskControl()
        activeControl[id] = ctrl

        ctrl.job = scope.launch(Dispatchers.IO) {
            onDownloadProgress(id, DownloadStatus.PENDING, destFile.length(), 0L, 0L, -1L, destFile.absolutePath, null)
            queueSemaphore.withPermit {
                var conn: HttpURLConnection? = null
                try {
                    val existingBytes = if (destFile.exists()) destFile.length() else 0L
                    conn = (URL(url).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15_000
                        readTimeout = 20_000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", userAgent)
                        if (existingBytes > 0L) {
                            setRequestProperty("Range", "bytes=$existingBytes-")
                        }
                        if (!isPrivate) {
                            val cookie = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()
                            if (!cookie.isNullOrBlank()) setRequestProperty("Cookie", cookie)
                        }
                    }

                    val code = conn.responseCode
                    val supportsResume = code == HttpURLConnection.HTTP_PARTIAL && existingBytes > 0L
                    val offset = if (supportsResume) existingBytes else 0L
                    val contentLen = conn.contentLengthLong
                    val totalBytes = if (contentLen > 0L) offset + contentLen else -1L

                    val fos = FileOutputStream(destFile, supportsResume)
                    val input = conn.inputStream
                    val buffer = ByteArray(32 * 1024)

                    var downloaded = offset
                    var lastTickMs = System.currentTimeMillis()
                    var bytesSinceTick = 0L

                    fos.use { output ->
                        input.use { inp ->
                            while (true) {
                                if (ctrl.cancelled.get()) {
                                    onDownloadProgress(id, DownloadStatus.CANCELLED, 0L, totalBytes, 0L, -1L, destFile.absolutePath, null)
                                    return@withPermit
                                }
                                if (ctrl.paused.get()) {
                                    onDownloadProgress(id, DownloadStatus.PAUSED, downloaded, totalBytes, 0L, -1L, destFile.absolutePath, null)
                                    return@withPermit
                                }

                                val read = inp.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                bytesSinceTick += read

                                val now = System.currentTimeMillis()
                                val dt = now - lastTickMs
                                if (dt >= 550L) {
                                    val speedBps = (bytesSinceTick * 1000L) / dt.coerceAtLeast(1L)
                                    val eta = if (totalBytes > downloaded && speedBps > 0L) {
                                        (totalBytes - downloaded) / speedBps
                                    } else -1L
                                    onDownloadProgress(
                                        id, DownloadStatus.RUNNING, downloaded, totalBytes, speedBps, eta, destFile.absolutePath, null
                                    )
                                    lastTickMs = now
                                    bytesSinceTick = 0L
                                }
                            }
                        }
                    }

                    val publicUri = publishToPublicDownloads(destFile, mimeType)
                        ?: FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", destFile).toString()

                    onDownloadProgress(
                        id,
                        DownloadStatus.COMPLETED,
                        downloaded,
                        if (totalBytes > 0) totalBytes else downloaded,
                        0L,
                        0L,
                        destFile.absolutePath,
                        publicUri
                    )
                } catch (e: Exception) {
                    if (ctrl.paused.get()) {
                        onDownloadProgress(id, DownloadStatus.PAUSED, destFile.length(), 0L, 0L, -1L, destFile.absolutePath, null)
                    } else if (!ctrl.cancelled.get()) {
                        onDownloadProgress(id, DownloadStatus.FAILED, destFile.length(), 0L, 0L, -1L, destFile.absolutePath, null)
                    }
                } finally {
                    conn?.disconnect()
                    activeControl.remove(id)
                }
            }
        }
    }

    private fun publishToPublicDownloads(file: File, mimeType: String): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, file.name)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/VEYRA")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { inp -> inp.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri.toString()
        }.getOrNull()
    }

    fun openDownloadedFile(item: DownloadItem): Boolean {
        val uriStr = item.localUri
        val pathStr = item.localPath
        return runCatching {
            val contentUri = when {
                !uriStr.isNullOrBlank() && uriStr.startsWith("content://") -> Uri.parse(uriStr)
                !pathStr.isNullOrBlank() && File(pathStr).exists() -> FileProvider.getUriForFile(
                    context, "${context.packageName}.fileprovider", File(pathStr)
                )
                !uriStr.isNullOrBlank() -> Uri.parse(uriStr)
                else -> return false
            }
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, item.mimeType)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun uniqueFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val base = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "")
        var idx = 1
        while (candidate.exists()) {
            val next = if (ext.isNotEmpty() && base != name) "$base ($idx).$ext" else "$name ($idx)"
            candidate = File(dir, next)
            idx++
        }
        return candidate
    }
}
