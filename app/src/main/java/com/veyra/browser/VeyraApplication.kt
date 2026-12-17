package com.veyra.browser

import android.app.Application
import com.veyra.browser.data.local.CredentialVault
import com.veyra.browser.data.local.SettingsRepository
import com.veyra.browser.data.repository.BrowserRepository

class VeyraApplication : Application() {
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var browserRepository: BrowserRepository
        private set
    lateinit var credentialVault: CredentialVault
        private set

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        browserRepository = BrowserRepository(this)
        credentialVault = CredentialVault(this)
    }
}
