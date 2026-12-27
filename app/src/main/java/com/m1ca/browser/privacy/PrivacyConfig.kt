package com.m1ca.browser.privacy

import android.content.Context
import android.content.SharedPreferences
import com.m1ca.browser.data.VibeMode
import java.util.concurrent.ConcurrentHashMap

class PrivacyConfig(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("m1ca_privacy_prefs", Context.MODE_PRIVATE)

    val sessionAllowedHttpHosts: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** Hosts the user chose to open despite a TLS error — this session only. */
    val sessionAllowedTlsHosts: MutableSet<String> = ConcurrentHashMap.newKeySet()

    var onboardingCompleted: Boolean
        get() = prefs.getBoolean("onboarding_done", false)
        set(v) = prefs.edit().putBoolean("onboarding_done", v).apply()

    var adBlockEnabled: Boolean
        get() = prefs.getBoolean("adblock", true)
        set(v) = prefs.edit().putBoolean("adblock", v).apply()

    var cosmeticFilterEnabled: Boolean
        get() = prefs.getBoolean("cosmetic", true)
        set(v) = prefs.edit().putBoolean("cosmetic", v).apply()

    var urlSanitizerEnabled: Boolean
        get() = prefs.getBoolean("url_sanitizer", true)
        set(v) = prefs.edit().putBoolean("url_sanitizer", v).apply()

    var httpsOnly: Boolean
        get() = prefs.getBoolean("https_only", true)
        set(v) = prefs.edit().putBoolean("https_only", v).apply()

    var antiFingerprint: Boolean
        get() = prefs.getBoolean("anti_fp", true)
        set(v) = prefs.edit().putBoolean("anti_fp", v).apply()

    var blockThirdPartyCookies: Boolean
        get() = prefs.getBoolean("block_3p_cookies", true)
        set(v) = prefs.edit().putBoolean("block_3p_cookies", v).apply()

    var javaScriptEnabled: Boolean
        get() = prefs.getBoolean("js_enabled", true)
        set(v) = prefs.edit().putBoolean("js_enabled", v).apply()

    var blockPopups: Boolean
        get() = prefs.getBoolean("block_popups", true)
        set(v) = prefs.edit().putBoolean("block_popups", v).apply()

    var blockAutoplay: Boolean
        get() = prefs.getBoolean("block_autoplay", true)
        set(v) = prefs.edit().putBoolean("block_autoplay", v).apply()

    var antiScreenshot: Boolean
        get() = prefs.getBoolean("anti_screenshot", true)
        set(v) = prefs.edit().putBoolean("anti_screenshot", v).apply()

    var autoWipeOnBackground: Boolean
        get() = prefs.getBoolean("wipe_on_bg", false)
        set(v) = prefs.edit().putBoolean("wipe_on_bg", v).apply()

    var desktopMode: Boolean
        get() = prefs.getBoolean("desktop_mode", false)
        set(v) = prefs.edit().putBoolean("desktop_mode", v).apply()

    var appDarkMode: Boolean
        get() = prefs.getBoolean("app_dark_mode", false)
        set(v) = prefs.edit().putBoolean("app_dark_mode", v).apply()

    var smartWebDarkMode: Boolean
        get() = prefs.getBoolean("smart_web_dark", false)
        set(v) = prefs.edit().putBoolean("smart_web_dark", v).apply()

    var immersiveMode: Boolean
        get() = prefs.getBoolean("immersive_mode", false)
        set(v) = prefs.edit().putBoolean("immersive_mode", v).apply()

    var bionicReadingEnabled: Boolean
        get() = prefs.getBoolean("bionic_reading", true)
        set(v) = prefs.edit().putBoolean("bionic_reading", v).apply()

    var weatherCity: String
        get() = prefs.getString("weather_city", "AUTO") ?: "AUTO"
        set(v) = prefs.edit().putString("weather_city", v).apply()

    var downloadThreads: Int
        get() = prefs.getInt("download_threads", 6).coerceIn(2, 8)
        set(v) = prefs.edit().putInt("download_threads", v.coerceIn(2, 8)).apply()

    var vibeMode: VibeMode
        get() = VibeMode.fromName(prefs.getString("vibe_mode", VibeMode.NORMAL.name))
        set(v) = prefs.edit().putString("vibe_mode", v.name).apply()

    var searchEngine: SearchEngine
        get() = SearchEngine.fromName(prefs.getString("search_engine", SearchEngine.GOOGLE.name))
        set(v) = prefs.edit().putString("search_engine", v.name).apply()

    var readerFontSizeSp: Int
        get() = prefs.getInt("reader_font_sp", 17)
        set(v) = prefs.edit().putInt("reader_font_sp", v.coerceIn(13, 26)).apply()

    var readerUseSerif: Boolean
        get() = prefs.getBoolean("reader_serif", false)
        set(v) = prefs.edit().putBoolean("reader_serif", v).apply()

    var aiProvider: String
        get() = prefs.getString("ai_provider", "ON_DEVICE") ?: "ON_DEVICE"
        set(v) = prefs.edit().putString("ai_provider", v.trim()).apply()

    var activeThemeId: String
        get() = prefs.getString("active_theme_id", "").orEmpty()
        set(v) = prefs.edit().putString("active_theme_id", v.trim()).apply()

    var aiEndpointUrl: String
        get() = prefs.getString("ai_endpoint", "").orEmpty()
        set(v) = prefs.edit().putString("ai_endpoint", v.trim()).apply()

    var aiApiKey: String
        get() = prefs.getString("ai_api_key", "").orEmpty()
        set(v) = prefs.edit().putString("ai_api_key", v.trim()).apply()

    var aiModelName: String
        get() = prefs.getString("ai_model", "gpt-4o-mini").orEmpty()
        set(v) = prefs.edit().putString("ai_model", v.trim().ifEmpty { "gpt-4o-mini" }).apply()

    /** Idle minutes before an automatic wipe; 0 disables. */
    var idleWipeMinutes: Int
        get() = prefs.getInt("idle_wipe_minutes", 0)
        set(v) = prefs.edit().putInt("idle_wipe_minutes", v.coerceIn(0, 240)).apply()

    /** SessionSandbox.WipeLevel ordinal used by the idle timer and the exit path. */
    var wipeLevel: Int
        get() = prefs.getInt("wipe_level", 1)
        set(v) = prefs.edit().putInt("wipe_level", v.coerceIn(0, 2)).apply()

    /** Downloads are only saved when a checksum was supplied and matched. */
    var requireDownloadChecksum: Boolean
        get() = prefs.getBoolean("dl_require_checksum", false)
        set(v) = prefs.edit().putBoolean("dl_require_checksum", v).apply()

    /** Open tabs snapshot as JSON: {"active": n, "tabs":[{url,title,space}]}. */
    var openTabsJson: String
        get() = prefs.getString("open_tabs_json", "") ?: ""
        set(v) = prefs.edit().putString("open_tabs_json", v).apply()

    /** Queued downloads snapshot: [{id,url,fileName,mimeType}] resumed on next launch. */
    var pendingDownloadsJson: String
        get() = prefs.getString("pending_downloads_json", "") ?: ""
        set(v) = prefs.edit().putString("pending_downloads_json", v).apply()

    /**
     * Hosts the user has explicitly approved for a BYOK endpoint this session.
     * In memory only: a pasted endpoint must be re-confirmed after a restart.
     */
    val sessionConfirmedByokHosts: MutableSet<String> = ConcurrentHashMap.newKeySet()

    fun clearSessionOverrides() {
        sessionAllowedHttpHosts.clear()
        sessionAllowedTlsHosts.clear()
        sessionConfirmedByokHosts.clear()
    }
}
