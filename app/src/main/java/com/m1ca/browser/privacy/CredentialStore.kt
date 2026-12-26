package com.m1ca.browser.privacy

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Saved logins, encrypted at rest.
 *
 * The AES-256 key lives in AndroidKeyStore and never leaves it; the JSON blob
 * in SharedPreferences holds only IV + ciphertext (AES/GCM, 128-bit tag). If
 * the keystore key is lost (restore to another device, factory reset) decryption
 * fails and the store reports empty rather than crashing.
 *
 * Hosts are stored bare (www. stripped) to match SitePermissions.hostOf.
 */
object CredentialStore {

    private const val KEY_ALIAS = "m1ca.credentials.v1"
    private const val PREFS = "m1ca_credentials"
    private const val BLOB_KEY = "blob"

    data class Credential(val host: String, val username: String, val password: String)

    @Synchronized
    fun listFor(context: Context, host: String): List<Credential> {
        val h = host.lowercase().removePrefix("www.")
        return all(context).filter { it.host == h }
    }

    @Synchronized
    fun save(context: Context, host: String, username: String, password: String): Boolean {
        val h = host.lowercase().removePrefix("www.")
        if (h.isEmpty() || password.isEmpty()) return false
        val current = all(context).filterNot { it.host == h && it.username == username }.toMutableList()
        current.add(Credential(h, username, password))
        return write(context, current)
    }

    @Synchronized
    fun remove(context: Context, host: String, username: String): Boolean {
        val h = host.lowercase().removePrefix("www.")
        val current = all(context).filterNot { it.host == h && it.username == username }
        return write(context, current)
    }

    @Synchronized
    fun hosts(context: Context): List<String> = all(context).map { it.host }.distinct()

    @Synchronized
    fun all(context: Context): List<Credential> {
        val blob = prefs(context).getString(BLOB_KEY, null) ?: return emptyList()
        val json = runCatching { decrypt(blob) }.getOrNull() ?: return emptyList()
        val arr = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        val out = ArrayList<Credential>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(Credential(o.optString("host"), o.optString("username"), o.optString("password")))
        }
        return out
    }

    private fun write(context: Context, list: List<Credential>): Boolean = runCatching {
        val arr = JSONArray()
        for (c in list) {
            arr.put(JSONObject().put("host", c.host).put("username", c.username).put("password", c.password))
        }
        prefs(context).edit().putString(BLOB_KEY, encrypt(arr.toString())).apply()
        true
    }.getOrDefault(false)

    private fun secretKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(ct, Base64.NO_WRAP)
    }

    private fun decrypt(blob: String): String {
        val parts = blob.split(":")
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val ct = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ct), Charsets.UTF_8)
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
