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
import com.veil.browser.bookmarks.Bookmark
import com.veil.browser.bookmarks.BookmarkStore

/**
 * Local-only Bookmarks dialog (zero cloud sync).
 */
object BookmarksDialog {

    fun show(
        context: Context,
        store: BookmarkStore,
        onOpenUrl: (String) -> Unit,
        onChanged: () -> Unit
    ) {
        val density = context.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val bookmarks = store.getAll()
        lateinit var dialog: AlertDialog

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setBackgroundColor(Color.parseColor("#131924"))
        }

        if (bookmarks.isEmpty()) {
            container.addView(TextView(context).apply {
                text = "Belum ada bookmark lokal.\nSemua bookmark disimpan hanya di perangkat ini tanpa sinkronisasi cloud."
                setTextColor(Color.parseColor("#9CA3AF"))
                textSize = 13f
                setPadding(dp(8), dp(16), dp(8), dp(16))
            })
        } else {
            bookmarks.forEach { bm: Bookmark ->
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(12), dp(10), dp(8), dp(10))
                    setBackgroundColor(Color.parseColor("#1B2434"))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(8) }
                    setOnClickListener {
                        dialog.dismiss()
                        onOpenUrl(bm.url)
                    }
                }

                val info = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                info.addView(TextView(context).apply {
                    text = bm.title
                    setTextColor(Color.parseColor("#F3F4F6"))
                    textSize = 14f
                    setTypeface(null, Typeface.BOLD)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
                info.addView(TextView(context).apply {
                    text = bm.url
                    setTextColor(Color.parseColor("#9CA3AF"))
                    textSize = 11f
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })

                val deleteBtn = TextView(context).apply {
                    text = "✕"
                    setTextColor(Color.parseColor("#FCA5A5"))
                    textSize = 15f
                    setPadding(dp(12), dp(6), dp(10), dp(6))
                    setOnClickListener {
                        store.remove(bm.url)
                        onChanged()
                        dialog.dismiss()
                        show(context, store, onOpenUrl, onChanged)
                    }
                }

                row.addView(info)
                row.addView(deleteBtn)
                container.addView(row)
            }
        }

        val scroll = ScrollView(context).apply { addView(container) }

        val builder = AlertDialog.Builder(context, R.style.VeilAlertDialog)
            .setTitle("Bookmark Lokal (${bookmarks.size})")
            .setView(scroll)
            .setNegativeButton("Tutup", null)

        if (bookmarks.isNotEmpty()) {
            builder.setNeutralButton("Hapus Semua") { _, _ ->
                store.clearAll()
                onChanged()
            }
        }

        dialog = builder.create()
        dialog.show()
    }
}
