package com.veil.browser

import android.app.Application
import com.veil.browser.privacy.AdBlockEngine
import com.veil.browser.privacy.PrivacyCleaner
import com.veil.browser.privacy.PrivacyConfig
import java.util.concurrent.Executors

class VeilApplication : Application() {

    lateinit var adBlockEngine: AdBlockEngine
        private set

    lateinit var privacyConfig: PrivacyConfig
        private set

    private val ioExecutor = Executors.newSingleThreadExecutor()

    override fun onCreate() {
        super.onCreate()
        privacyConfig = PrivacyConfig(this)
        adBlockEngine = AdBlockEngine()

        // Defense-in-depth: wipe any residual session data left over from an abrupt OS kill,
        // and pre-load the ad/tracker blocklist off the UI thread for instant cold start.
        ioExecutor.execute {
            adBlockEngine.loadFromAssets(this)
            PrivacyCleaner.shredDiskOnly(this)
        }
    }
}
