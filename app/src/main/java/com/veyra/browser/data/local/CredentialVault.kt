package com.veyra.browser.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.veyra.browser.data.model.AutofillProfile
import com.veyra.browser.data.model.SavedCredential
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class CredentialVault(context: Context) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val prefs: SharedPreferences = createEncryptedOrFallbackPrefs(context.applicationContext)

    private fun createEncryptedOrFallbackPrefs(appCtx: Context): SharedPreferences {
        return runCatching {
            val masterKey = MasterKey.Builder(appCtx)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                appCtx,
                "veyra_encrypted_vault",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrElse {
            // If Android Keystore key was invalidated (backup/reinstall), reset the encrypted prefs file cleanly
            runCatching { appCtx.deleteSharedPreferences("veyra_encrypted_vault") }
            appCtx.getSharedPreferences("veyra_vault_fallback", Context.MODE_PRIVATE)
        }
    }

    private val _credentials = MutableStateFlow(loadCredentials())
    val credentials: StateFlow<List<SavedCredential>> = _credentials.asStateFlow()

    private val _autofillProfile = MutableStateFlow(loadAutofillProfile())
    val autofillProfile: StateFlow<AutofillProfile> = _autofillProfile.asStateFlow()

    private fun loadCredentials(): List<SavedCredential> {
        val raw = runCatching { prefs.getString(KEY_CREDENTIALS, null) }.getOrNull() ?: return emptyList()
        return runCatching { json.decodeFromString<List<SavedCredential>>(raw) }
            .getOrDefault(emptyList())
            .sortedByDescending { it.updatedAt }
    }

    private fun loadAutofillProfile(): AutofillProfile {
        val raw = runCatching { prefs.getString(KEY_AUTOFILL, null) }.getOrNull() ?: return AutofillProfile()
        return runCatching { json.decodeFromString<AutofillProfile>(raw) }
            .getOrDefault(AutofillProfile())
    }

    fun saveCredential(origin: String, username: String, password: String) {
        val normalizedOrigin = normalizeOrigin(origin)
        if (normalizedOrigin.isBlank() || username.isBlank() || password.isBlank()) return
        val current = _credentials.value.toMutableList()
        val existingIdx = current.indexOfFirst {
            it.origin.equals(normalizedOrigin, ignoreCase = true) && it.username == username
        }
        val entry = SavedCredential(
            id = if (existingIdx >= 0) current[existingIdx].id else UUID.randomUUID().toString(),
            origin = normalizedOrigin,
            username = username,
            password = password,
            updatedAt = System.currentTimeMillis()
        )
        if (existingIdx >= 0) {
            current[existingIdx] = entry
        } else {
            current.add(0, entry)
        }
        persistCredentials(current)
    }

    fun updateCredential(credential: SavedCredential) {
        val current = _credentials.value.map {
            if (it.id == credential.id) credential.copy(updatedAt = System.currentTimeMillis()) else it
        }
        persistCredentials(current)
    }

    fun deleteCredential(id: String) {
        val current = _credentials.value.filterNot { it.id == id }
        persistCredentials(current)
    }

    fun findForOrigin(urlOrHost: String): List<SavedCredential> {
        val host = normalizeOrigin(urlOrHost)
        if (host.isBlank()) return emptyList()
        return _credentials.value.filter {
            it.origin.equals(host, ignoreCase = true) ||
                host.endsWith(".${it.origin}", ignoreCase = true) ||
                it.origin.endsWith(".$host", ignoreCase = true)
        }
    }

    fun saveAutofillProfile(profile: AutofillProfile) {
        prefs.edit().putString(KEY_AUTOFILL, json.encodeToString(profile)).apply()
        _autofillProfile.value = profile
    }

    fun clearAll() {
        prefs.edit().clear().apply()
        _credentials.value = emptyList()
        _autofillProfile.value = AutofillProfile()
    }

    private fun persistCredentials(list: List<SavedCredential>) {
        val sorted = list.sortedByDescending { it.updatedAt }
        prefs.edit().putString(KEY_CREDENTIALS, json.encodeToString(sorted)).apply()
        _credentials.value = sorted
    }

    companion object {
        private const val KEY_CREDENTIALS = "credentials_v1"
        private const val KEY_AUTOFILL = "autofill_v1"

        fun normalizeOrigin(input: String): String {
            val trimmed = input.trim()
            if (trimmed.isEmpty()) return ""
            return runCatching {
                val uri = java.net.URI(
                    if (trimmed.contains("://")) trimmed else "https://$trimmed"
                )
                (uri.host ?: trimmed).removePrefix("www.").lowercase()
            }.getOrDefault(trimmed.lowercase())
        }
    }
}
