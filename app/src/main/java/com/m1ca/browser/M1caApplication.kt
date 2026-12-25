package com.m1ca.browser

import android.app.Application
import com.m1ca.browser.privacy.AdBlockEngine
import com.m1ca.browser.privacy.PrivacyCleaner
import com.m1ca.browser.privacy.PrivacyConfig
import java.util.concurrent.Executors

class M1caApplication : Application() {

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
