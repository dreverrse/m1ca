package com.veil.browser.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.SwitchCompat
import com.veil.browser.R
import com.veil.browser.browser.BrowserTab
import com.veil.browser.privacy.PrivacyConfig
import com.veil.browser.privacy.SearchEngine

/**
 * Interactive Privacy Shield Control Panel.
 * Displays live blocked stats and allows instant toggling of all privacy defenses.
 */
object PrivacyShieldDialog {

    fun show(
        context: Context,
        config: PrivacyConfig,
        activeTab: BrowserTab?,
        sessionBlockedTotal: Int,
        sessionStrippedTotal: Int,
        blocklistDomainCount: Int,
        onConfigChanged: (reloadPage: Boolean) -> Unit,
        onAntiScreenshotChanged: (enabled: Boolean) -> Unit
    ) {
        val density = context.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(10))
            setBackgroundColor(Color.parseColor("#131924"))
        }

        // Stats banner
        val tabBlocked = activeTab?.blockedCount ?: 0
        val httpsStatus = when {
            activeTab == null || activeTab.isHomePage -> "Halaman Lokal Aman"
            activeTab.isSecureHttps -> "HTTPS Terenkripsi"
            else -> "HTTP Tidak Terenkripsi"
        }

        val statsText = TextView(context).apply {
            text = "Tab ini: $tabBlocked diblokir  •  Sesi ini: $sessionBlockedTotal iklan/pelacak\n" +
                "Parameter pelacak dihapus: $sessionStrippedTotal  •  Aturan domain: $blocklistDomainCount+\n" +
                "Status koneksi: $httpsStatus"
            setTextColor(Color.parseColor("#34D399"))
            textSize = 12f
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundColor(Color.parseColor("#0B0E14"))
        }
        root.addView(statsText)

        var needsReload = false

        fun addToggle(
            title: String,
            subtitle: String,
            initial: Boolean,
            reloadOnChange: Boolean = true,
            onToggle: (Boolean) -> Unit
        ) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(10), 0, dp(10))
            }
            val textCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            textCol.addView(TextView(context).apply {
                text = title
                setTextColor(Color.parseColor("#F3F4F6"))
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
            })
            textCol.addView(TextView(context).apply {
                text = subtitle
                setTextColor(Color.parseColor("#9CA3AF"))
                textSize = 12f
            })
            val sw = SwitchCompat(context).apply {
                isChecked = initial
                setOnCheckedChangeListener { _, checked ->
                    onToggle(checked)
                    if (reloadOnChange) needsReload = true
                }
            }
            row.addView(textCol)
            row.addView(sw)
            root.addView(row)
        }

        addToggle(
            title = "Ad & Tracker Blocker",
            subtitle = "Blokir domain iklan, skrip pelacak & sembunyikan banner kosong",
            initial = config.adBlockEnabled
        ) { config.adBlockEnabled = it }

        addToggle(
            title = "HTTPS-Only Mode",
            subtitle = "Paksa peningkatan ke HTTPS & blokir konten HTTP tidak aman",
            initial = config.httpsOnly
        ) { config.httpsOnly = it }

        addToggle(
            title = "Anti-Fingerprinting & Anti-WebRTC",
            subtitle = "User-Agent generik, samarkan Canvas/WebGL, blokir kebocoran IP WebRTC",
            initial = config.antiFingerprint
        ) { config.antiFingerprint = it }

        addToggle(
            title = "Blokir Third-Party Cookies",
            subtitle = "Cegah pelacakan lintas situs oleh cookie pihak ketiga",
            initial = config.blockThirdPartyCookies
        ) { config.blockThirdPartyCookies = it }

        addToggle(
            title = "Blokir Pop-up & Autoplay",
            subtitle = "Hentikan jendela pop-up iklan & pemutaran video otomatis",
            initial = config.blockPopups && config.blockAutoplay
        ) {
            config.blockPopups = it
            config.blockAutoplay = it
        }

        addToggle(
            title = "Aktifkan JavaScript",
            subtitle = "Matikan untuk mode baca super ringan & keamanan maksimum",
            initial = config.javaScriptEnabled
        ) { config.javaScriptEnabled = it }

        addToggle(
            title = "Mode Desktop",
            subtitle = "Gunakan User-Agent desktop Linux generik",
            initial = config.desktopMode
        ) { config.desktopMode = it }

        addToggle(
            title = "Anti-Screenshot & Sembunyikan di Recents",
            subtitle = "Mencegah tangkapan layar dan pratinjau aplikasi di App Switcher",
            initial = config.antiScreenshot,
            reloadOnChange = false
        ) {
            config.antiScreenshot = it
            onAntiScreenshotChanged(it)
        }

        addToggle(
            title = "Auto-Hapus saat ke Background",
            subtitle = "Hapus semua tab, cookie & cache begitu pindah aplikasi (saat ditutup selalu aktif)",
            initial = config.autoWipeOnBackground,
            reloadOnChange = false
        ) { config.autoWipeOnBackground = it }

        // Search engine picker button
        val engineRow = TextView(context).apply {
            text = "Mesin Pencari Privat: ${config.searchEngine.displayName}  (Ketuk untuk ubah)"
            setTextColor(Color.parseColor("#10B981"))
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(10), dp(12), dp(10), dp(12))
            setBackgroundColor(Color.parseColor("#1B2434"))
            setOnClickListener {
                showSearchEnginePicker(context, config) { selected ->
                    text = "Mesin Pencari Privat: ${selected.displayName}  (Ketuk untuk ubah)"
                }
            }
        }
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(8) }
        root.addView(engineRow, lp)

        val scroll = ScrollView(context).apply {
            addView(root)
        }

        AlertDialog.Builder(context, R.style.VeilAlertDialog)
            .setTitle("Perisai Privasi Veil")
            .setView(scroll)
            .setPositiveButton("Terapkan") { _, _ ->
                onConfigChanged(needsReload)
            }
            .setNegativeButton("Tutup") { _, _ ->
                onConfigChanged(false)
            }
            .show()
    }

    private fun showSearchEnginePicker(
        context: Context,
        config: PrivacyConfig,
        onSelected: (SearchEngine) -> Unit
    ) {
        val engines = SearchEngine.entries.toTypedArray()
        val labels = engines.map { it.displayName }.toTypedArray()
        val currentIdx = engines.indexOf(config.searchEngine).coerceAtLeast(0)

        AlertDialog.Builder(context, R.style.VeilAlertDialog)
            .setTitle("Pilih Mesin Pencari Privat")
            .setSingleChoiceItems(labels, currentIdx) { dialog, which ->
                val picked = engines[which]
                config.searchEngine = picked
                onSelected(picked)
                dialog.dismiss()
            }
            .setNegativeButton("Batal", null)
            .show()
    }
}
