package com.veyra.browser.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.veyra.browser.data.model.DownloadStatus
import com.veyra.browser.data.model.PermissionPolicy

class VeyraTypeConverters {
    @TypeConverter
    fun fromDownloadStatus(value: DownloadStatus): String = value.name

    @TypeConverter
    fun toDownloadStatus(value: String): DownloadStatus =
        runCatching { DownloadStatus.valueOf(value) }.getOrDefault(DownloadStatus.PENDING)

    @TypeConverter
    fun fromPermissionPolicy(value: PermissionPolicy): String = value.name

    @TypeConverter
    fun toPermissionPolicy(value: String): PermissionPolicy =
        runCatching { PermissionPolicy.valueOf(value) }.getOrDefault(PermissionPolicy.ASK)
}

@Database(
    entities = [
        BookmarkEntity::class,
        HistoryEntity::class,
        DownloadEntity::class,
        SitePermissionEntity::class,
        ShortcutEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(VeyraTypeConverters::class)
abstract class VeyraDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun historyDao(): HistoryDao
    abstract fun downloadDao(): DownloadDao
    abstract fun sitePermissionDao(): SitePermissionDao
    abstract fun shortcutDao(): ShortcutDao

    companion object {
        @Volatile
        private var INSTANCE: VeyraDatabase? = null

        fun getInstance(context: Context): VeyraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VeyraDatabase::class.java,
                    "veyra_browser.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
