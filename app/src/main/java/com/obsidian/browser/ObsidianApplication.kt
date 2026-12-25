package com.obsidian.browser

import android.app.Application
import com.obsidian.browser.privacy.AdBlockEngine
import com.obsidian.browser.privacy.PrivacyCleaner
import com.obsidian.browser.privacy.PrivacyConfig
import java.util.concurrent.Executors

class ObsidianApplication : Application() {

    lateinit var privacyConfig: PrivacyConfig
        private set

    lateinit var adBlockEngine: AdBlockEngine
        private set

    private val ioExecutor = Executors.newSingleThreadExecutor()

    override fun onCreate() {
        super.onCreate()
        privacyConfig = PrivacyConfig(this)
        adBlockEngine = AdBlockEngine()

        ioExecutor.execute {
            adBlockEngine.loadFromAssets(this)
            PrivacyCleaner.shredDiskOnly(this)
        }
    }
}
