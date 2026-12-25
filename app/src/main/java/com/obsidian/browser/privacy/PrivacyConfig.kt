package com.obsidian.browser.privacy

import android.content.Context
import android.content.SharedPreferences
import java.util.concurrent.ConcurrentHashMap

class PrivacyConfig(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val sessionAllowedHttpHosts: MutableSet<String> = ConcurrentHashMap.newKeySet()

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

    var searchEngine: SearchEngine
        get() = SearchEngine.fromName(prefs.getString("search_engine", SearchEngine.DUCKDUCKGO.name))
        set(v) = prefs.edit().putString("search_engine", v.name).apply()

    var readerFontSizeSp: Int
        get() = prefs.getInt("reader_font_sp", 17)
        set(v) = prefs.edit().putInt("reader_font_sp", v.coerceIn(13, 26)).apply()

    var readerUseSerif: Boolean
        get() = prefs.getBoolean("reader_serif", false)
        set(v) = prefs.edit().putBoolean("reader_serif", v).apply()

    // Optional BYOK OpenAI-compatible AI endpoint (blank = 100% local on-device engine)
    var aiEndpointUrl: String
        get() = prefs.getString("ai_endpoint", "").orEmpty()
        set(v) = prefs.edit().putString("ai_endpoint", v.trim()).apply()

    var aiApiKey: String
        get() = prefs.getString("ai_api_key", "").orEmpty()
        set(v) = prefs.edit().putString("ai_api_key", v.trim()).apply()

    var aiModelName: String
        get() = prefs.getString("ai_model", "gpt-4o-mini").orEmpty()
        set(v) = prefs.edit().putString("ai_model", v.trim().ifEmpty { "gpt-4o-mini" }).apply()

    var premiumPreviewActive: Boolean
        get() = prefs.getBoolean("premium_preview", false)
        set(v) = prefs.edit().putBoolean("premium_preview", v).apply()

    fun clearSessionOverrides() {
        sessionAllowedHttpHosts.clear()
    }

    companion object {
        private const val PREFS_NAME = "obsidian_privacy_prefs"
    }
}
