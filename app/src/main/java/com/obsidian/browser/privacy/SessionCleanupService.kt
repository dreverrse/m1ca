package com.obsidian.browser.privacy

import android.app.Service
import android.content.Intent
import android.os.IBinder

class SessionCleanupService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY

    override fun onTaskRemoved(rootIntent: Intent?) {
        PrivacyCleaner.shredAll(applicationContext)
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }
}
