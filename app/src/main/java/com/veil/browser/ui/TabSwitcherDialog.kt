package com.veil.browser.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.TextUtils
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.veil.browser.R
import com.veil.browser.browser.BrowserTab

/**
 * Lightweight dark-themed Multi-Tab Switcher modal.
 */
object TabSwitcherDialog {

    fun show(
        context: Context,
        tabs: List<BrowserTab>,
        activeTabId: String?,
        onSelectTab: (Int) -> Unit,
        onCloseTab: (Int) -> Unit,
        onNewTab: () -> Unit,
        onBurnAll: () -> Unit
    ) {
        val density = context.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        lateinit var dialog: AlertDialog

        val listContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setBackgroundColor(Color.parseColor("#131924"))
        }

        tabs.forEachIndexed { index, tab ->
            val isActive = tab.id == activeTabId
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(10), dp(8), dp(10))
                setBackgroundColor(
                    if (isActive) Color.parseColor("#07271E") else Color.parseColor("#1B2434")
                )
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
                setOnClickListener {
                    dialog.dismiss()
                    onSelectTab(index)
                }
            }

            val infoCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }

            infoCol.addView(TextView(context).apply {
                text = tab.title.ifBlank { "Tab ${index + 1}" }
                setTextColor(if (isActive) Color.parseColor("#34D399") else Color.parseColor("#F3F4F6"))
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })

            infoCol.addView(TextView(context).apply {
                val blockedSuffix = if (tab.blockedCount > 0) " • ${tab.blockedCount} diblokir" else ""
                text = "${tab.currentUrl}$blockedSuffix"
                setTextColor(Color.parseColor("#9CA3AF"))
                textSize = 11f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })

            val closeBtn = TextView(context).apply {
                text = "✕"
                setTextColor(Color.parseColor("#FCA5A5"))
                textSize = 16f
                setPadding(dp(12), dp(6), dp(10), dp(6))
                setOnClickListener {
                    dialog.dismiss()
                    onCloseTab(index)
                }
            }

            row.addView(infoCol)
            row.addView(closeBtn)
            listContainer.addView(row)
        }

        val scroll = ScrollView(context).apply {
            addView(listContainer)
        }

        dialog = AlertDialog.Builder(context, R.style.VeilAlertDialog)
            .setTitle("Tab Terbuka (${tabs.size})")
            .setView(scroll)
            .setPositiveButton("+ Tab Baru") { _, _ -> onNewTab() }
            .setNeutralButton("Bakar Semua") { _, _ -> onBurnAll() }
            .setNegativeButton("Tutup", null)
            .create()

        dialog.show()
    }
}
