package com.m1ca.browser.privacy

import android.content.Context
import android.webkit.PermissionRequest

/**
 * Per-site permission decisions (camera, microphone, location).
 *
 * The old behaviour was a blanket deny in onPermissionRequest — safe, but it
 * killed legitimate uses (QR scanner, voice input, maps). The browser now keeps
 * a decision per (host, resource): ASK shows a prompt, ALLOW grants, DENY
 * refuses. Stored in its own preferences file, cleared by the session wipe
 * paths that call clearAll().
 */
object SitePermissions {

    enum class Resource { CAMERA, MICROPHONE, LOCATION }
    enum class State { ASK, ALLOW, DENY }

    private const val PREFS = "m1ca_site_permissions"

    fun hostOf(origin: String?): String =
        AdBlockEngine.extractHost(origin.orEmpty().lowercase()).orEmpty().removePrefix("www.")

    /** Maps a WebView PermissionRequest resource constant to our resource. */
    fun resourceFor(webResource: String): Resource? = when (webResource) {
        PermissionRequest.RESOURCE_VIDEO_CAPTURE -> Resource.CAMERA
        PermissionRequest.RESOURCE_AUDIO_CAPTURE -> Resource.MICROPHONE
        else -> null
    }

    fun state(context: Context, host: String, resource: Resource): State {
        val v = prefs(context).getString("$host|${resource.name}", null) ?: return State.ASK
        return if (v == "allow") State.ALLOW else State.DENY
    }

    fun set(context: Context, host: String, resource: Resource, state: State) {
        val e = prefs(context).edit()
        val key = "$host|${resource.name}"
        if (state == State.ASK) e.remove(key)
        else e.putString(key, if (state == State.ALLOW) "allow" else "deny")
        e.apply()
    }

    fun clearHost(context: Context, host: String) {
        val p = prefs(context)
        val e = p.edit()
        for (k in p.all.keys) if (k.startsWith("$host|")) e.remove(k)
        e.apply()
    }

    fun clearAll(context: Context) {
        prefs(context).edit().clear().apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
