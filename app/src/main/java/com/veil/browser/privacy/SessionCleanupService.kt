package com.veil.browser.privacy

import android.app.Service
import android.content.Intent
import android.os.IBinder

/**
 * Lightweight background hook whose sole purpose is to catch Android's onTaskRemoved()
 * (when the user swipes Veil Browser away from Recents) and shred all ephemeral browsing traces.
 */
class SessionCleanupService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        PrivacyCleaner.shredAll(applicationContext)
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }
}
