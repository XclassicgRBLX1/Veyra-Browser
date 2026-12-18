package com.veyra.browser.engine

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.URLUtil
import androidx.core.content.FileProvider
import com.veyra.browser.rust.DownloadItem
import com.veyra.browser.rust.DownloadStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

class VeyraDownloadManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onDownloadStarted: (fileName: String, url: String, mimeType: String, systemId: Long) -> Unit,
    private val onDownloadProgress: (systemId: Long, status: DownloadStatus, downloaded: Long, total: Long, localUri: String?) -> Unit
) {
    private val systemManager =
        context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

    fun enqueueDownload(
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimeType: String?,
        isPrivate: Boolean
    ): Long? {
        val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
            .ifBlank { "veyra_download_${System.currentTimeMillis()}" }
        val resolvedMime = mimeType?.takeIf { it.isNotBlank() } ?: "application/octet-stream"

        return runCatching {
            val request = DownloadManager.Request(Uri.parse(url)).apply {
                setTitle(fileName)
                setDescription("VEYRA Browser Download")
                setMimeType(resolvedMime)
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                addRequestHeader("User-Agent", userAgent)
                if (!isPrivate) {
                    val cookies = CookieManager.getInstance().getCookie(url)
                    if (!cookies.isNullOrBlank()) {
                        addRequestHeader("Cookie", cookies)
                    }
                }
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "VEYRA/$fileName")
            }

            val sysId = systemManager.enqueue(request)
            onDownloadStarted(fileName, url, resolvedMime, sysId)
            pollDownloadProgress(sysId)
            sysId
        }.getOrNull()
    }

    private fun pollDownloadProgress(systemId: Long) {
        scope.launch(Dispatchers.IO) {
            var active = true
            var attempts = 0
            while (active && attempts < 600) {
                attempts++
                val query = DownloadManager.Query().setFilterById(systemId)
                var cursor: Cursor? = null
                try {
                    cursor = systemManager.query(query)
                    if (cursor != null && cursor.moveToFirst()) {
                        val statusCol = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                        val bytesCol = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                        val totalCol = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                        val uriCol = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)

                        val sysStatus = if (statusCol >= 0) cursor.getInt(statusCol) else DownloadManager.STATUS_PENDING
                        val downloaded = if (bytesCol >= 0) cursor.getLong(bytesCol) else 0L
                        val total = if (totalCol >= 0) cursor.getLong(totalCol) else 0L
                        val localUri = if (uriCol >= 0) cursor.getString(uriCol) else null

                        val mapped = when (sysStatus) {
                            DownloadManager.STATUS_SUCCESSFUL -> {
                                active = false
                                DownloadStatus.COMPLETED
                            }
                            DownloadManager.STATUS_FAILED -> {
                                active = false
                                DownloadStatus.FAILED
                            }
                            DownloadManager.STATUS_RUNNING -> DownloadStatus.RUNNING
                            else -> DownloadStatus.PENDING
                        }

                        onDownloadProgress(systemId, mapped, downloaded, total, localUri)
                    } else {
                        active = false
                    }
                } finally {
                    cursor?.close()
                }
                if (active) delay(800L)
            }
        }
    }

    fun cancelDownload(item: DownloadItem) {
        if (item.systemDownloadId > 0) {
            runCatching { systemManager.remove(item.systemDownloadId) }
        }
        onDownloadProgress(item.systemDownloadId, DownloadStatus.CANCELLED, item.downloadedBytes, item.totalBytes, item.localUri)
    }

    fun openDownloadedFile(item: DownloadItem): Boolean {
        val uriString = item.localUri ?: return false
        return runCatching {
            val rawUri = Uri.parse(uriString)
            val contentUri = if (rawUri.scheme == "file" && rawUri.path != null) {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    File(rawUri.path!!)
                )
            } else {
                rawUri
            }
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, item.mimeType)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
