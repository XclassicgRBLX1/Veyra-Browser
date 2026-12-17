package com.veyra.browser.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.veyra.browser.data.model.BrowserSettings
import com.veyra.browser.data.model.ClosedTabRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.veyraDataStore: DataStore<Preferences> by preferencesDataStore(name = "veyra_settings")

class SettingsRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val SETTINGS_JSON = stringPreferencesKey("settings_json")
        val TOTAL_ADS_BLOCKED = longPreferencesKey("total_ads_blocked")
        val TOTAL_TRACKERS_BLOCKED = longPreferencesKey("total_trackers_blocked")
        val CLOSED_TABS_JSON = stringPreferencesKey("closed_tabs_json")
        val SESSION_TABS_JSON = stringPreferencesKey("session_tabs_json")
    }

    val settingsFlow: Flow<BrowserSettings> = context.veyraDataStore.data.map { prefs ->
        val raw = prefs[Keys.SETTINGS_JSON]
        if (raw.isNullOrBlank()) {
            BrowserSettings()
        } else {
            runCatching { json.decodeFromString<BrowserSettings>(raw) }
                .getOrDefault(BrowserSettings())
        }
    }

    val totalBlockedFlow: Flow<Pair<Long, Long>> = context.veyraDataStore.data.map { prefs ->
        val ads = prefs[Keys.TOTAL_ADS_BLOCKED] ?: 0L
        val trackers = prefs[Keys.TOTAL_TRACKERS_BLOCKED] ?: 0L
        ads to trackers
    }

    val closedTabsFlow: Flow<List<ClosedTabRecord>> = context.veyraDataStore.data.map { prefs ->
        val raw = prefs[Keys.CLOSED_TABS_JSON]
        if (raw.isNullOrBlank()) emptyList()
        else runCatching { json.decodeFromString<List<ClosedTabRecord>>(raw) }.getOrDefault(emptyList())
    }

    suspend fun updateSettings(transform: (BrowserSettings) -> BrowserSettings) {
        context.veyraDataStore.edit { prefs ->
            val current = prefs[Keys.SETTINGS_JSON]?.let {
                runCatching { json.decodeFromString<BrowserSettings>(it) }.getOrNull()
            } ?: BrowserSettings()
            val updated = transform(current)
            prefs[Keys.SETTINGS_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun resetSettings() {
        context.veyraDataStore.edit { prefs ->
            prefs[Keys.SETTINGS_JSON] = json.encodeToString(BrowserSettings())
        }
    }

    suspend fun incrementBlockedCounters(adsDelta: Long = 0L, trackersDelta: Long = 0L) {
        if (adsDelta <= 0 && trackersDelta <= 0) return
        context.veyraDataStore.edit { prefs ->
            if (adsDelta > 0) {
                prefs[Keys.TOTAL_ADS_BLOCKED] = (prefs[Keys.TOTAL_ADS_BLOCKED] ?: 0L) + adsDelta
            }
            if (trackersDelta > 0) {
                prefs[Keys.TOTAL_TRACKERS_BLOCKED] =
                    (prefs[Keys.TOTAL_TRACKERS_BLOCKED] ?: 0L) + trackersDelta
            }
        }
    }

    suspend fun pushClosedTab(record: ClosedTabRecord) {
        if (record.isPrivate || record.url.isBlank()) return
        context.veyraDataStore.edit { prefs ->
            val list = prefs[Keys.CLOSED_TABS_JSON]?.let {
                runCatching { json.decodeFromString<List<ClosedTabRecord>>(it) }.getOrNull()
            } ?: emptyList()
            val updated = (listOf(record) + list).take(25)
            prefs[Keys.CLOSED_TABS_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun removeClosedTab(id: String) {
        context.veyraDataStore.edit { prefs ->
            val list = prefs[Keys.CLOSED_TABS_JSON]?.let {
                runCatching { json.decodeFromString<List<ClosedTabRecord>>(it) }.getOrNull()
            } ?: emptyList()
            prefs[Keys.CLOSED_TABS_JSON] = json.encodeToString(list.filterNot { it.id == id })
        }
    }

    suspend fun clearClosedTabs() {
        context.veyraDataStore.edit { prefs ->
            prefs.remove(Keys.CLOSED_TABS_JSON)
        }
    }

    suspend fun saveSessionUrls(urls: List<String>) {
        context.veyraDataStore.edit { prefs ->
            prefs[Keys.SESSION_TABS_JSON] = json.encodeToString(urls.filter { it.isNotBlank() }.take(20))
        }
    }

    suspend fun readSessionUrls(): List<String> {
        var result = emptyList<String>()
        context.veyraDataStore.edit { prefs ->
            val raw = prefs[Keys.SESSION_TABS_JSON]
            result = if (raw.isNullOrBlank()) emptyList()
            else runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
        }
        return result
    }
}
