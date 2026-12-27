package com.m1ca.browser.design

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class AppLanguage(val code: String, val displayName: String, val shortLabel: String) {
    INDONESIAN("id", "Bahasa Indonesia", "ID"),
    ENGLISH("en", "English", "EN");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: INDONESIAN
    }
}

/**
 * Lightweight reactive localization store (Bahasa Indonesia & English) for the m1ca UI.
 * Persisted in frontend UI preferences (`m1ca_ui_prefs`) with instant zero-restart switching.
 */
object M1caStrings {
    private const val PREFS_NAME = "m1ca_ui_prefs"
    private const val KEY_LANG = "app_language"
    private const val KEY_AI_ENABLED = "ai_master_enabled"
    private const val KEY_AI_CONTEXT = "ai_context_awareness"
    private const val KEY_AI_MEMORY = "ai_user_memory"

    var language by mutableStateOf(AppLanguage.INDONESIAN)
        private set

    var aiMasterEnabled by mutableStateOf(true)
        private set

    var aiContextAwareness by mutableStateOf(true)
        private set

    var aiUserMemory by mutableStateOf("")
        private set

    val isIndonesian: Boolean
        get() = language == AppLanguage.INDONESIAN

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        language = AppLanguage.fromCode(prefs.getString(KEY_LANG, AppLanguage.INDONESIAN.code))
        aiMasterEnabled = prefs.getBoolean(KEY_AI_ENABLED, true)
        aiContextAwareness = prefs.getBoolean(KEY_AI_CONTEXT, true)
        aiUserMemory = prefs.getString(KEY_AI_MEMORY, "").orEmpty()
    }

    fun setLanguage(context: Context, lang: AppLanguage) {
        language = lang
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_LANG, lang.code).apply()
    }

    fun setAiMasterEnabled(context: Context, enabled: Boolean) {
        aiMasterEnabled = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AI_ENABLED, enabled).apply()
    }

    fun setAiContextAwareness(context: Context, enabled: Boolean) {
        aiContextAwareness = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AI_CONTEXT, enabled).apply()
    }

    fun setAiUserMemory(context: Context, memory: String) {
        val clean = memory.trim().take(600)
        aiUserMemory = clean
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_AI_MEMORY, clean).apply()
    }
}

/** Reactive bilingual UI string selector: Indonesian when ID is active, English otherwise. */
fun tr(id: String, en: String): String = if (M1caStrings.isIndonesian) id else en
