package com.veyra.browser.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.veyra.browser.data.model.DownloadStatus
import com.veyra.browser.data.model.PermissionPolicy

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val folder: String = "General",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val visitCount: Int = 1,
    val lastVisitedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val url: String,
    val mimeType: String,
    val totalBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val status: DownloadStatus = DownloadStatus.PENDING,
    val localUri: String? = null,
    val systemDownloadId: Long = -1L,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "site_permissions")
data class SitePermissionEntity(
    @PrimaryKey val origin: String,
    val adShieldEnabled: Boolean = true,
    val javascriptEnabled: Boolean = true,
    val cookiesEnabled: Boolean = true,
    val popupsAllowed: Boolean = false,
    val cameraPolicy: PermissionPolicy = PermissionPolicy.ASK,
    val micPolicy: PermissionPolicy = PermissionPolicy.ASK,
    val locationPolicy: PermissionPolicy = PermissionPolicy.ASK,
    val notificationsPolicy: PermissionPolicy = PermissionPolicy.ASK,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_shortcuts")
data class ShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val colorHex: Long = 0xFFD95BFF,
    val sortOrder: Int = 0
)
