package com.veil.browser.browser

import com.veil.browser.bookmarks.Bookmark
import com.veil.browser.privacy.PrivacyConfig

/**
 * Generates zero-network local HTML pages:
 * 1. Minimalist dark Start Page with live privacy status & local bookmarks.
 * 2. HTTPS-Only warning page with explicit one-time HTTP override option.
 */
object StartPageHtml {

    fun buildHomePage(
        config: PrivacyConfig,
        bookmarks: List<Bookmark>,
        sessionBlockedTotal: Int
    ): String {
        val statusBadges = buildString {
            append(badge("AdBlock", config.adBlockEnabled))
            append(badge("HTTPS-Only", config.httpsOnly))
            append(badge("Anti-FP", config.antiFingerprint))
            append(badge("Ephemeral", true))
            if (!config.javaScriptEnabled) {
                append(badge("No-JS", true))
            }
        }

        val bookmarkCards = if (bookmarks.isEmpty()) {
            """<p class="empty">Belum ada bookmark lokal. Ketuk ikon bintang di bawah saat membuka situs untuk menyimpannya di perangkat ini saja.</p>"""
        } else {
            buildString {
                append("""<div class="bm-grid">""")
                bookmarks.take(12).forEach { bm ->
                    val safeUrl = escapeHtml(bm.url)
                    val safeTitle = escapeHtml(bm.title.take(28))
                    val initial = escapeHtml(bm.title.firstOrNull()?.uppercaseChar()?.toString() ?: "W")
                    append(
                        """
                        <a class="bm-card" href="$safeUrl">
                          <span class="bm-icon">$initial</span>
                          <span class="bm-title">$safeTitle</span>
                        </a>
                        """.trimIndent()
                    )
                }
                append("</div>")
            }
        }

        val blockedInfo = if (sessionBlockedTotal > 0) {
            """<div class="stat">$sessionBlockedTotal iklan &amp; pelacak diblokir sesi ini</div>"""
        } else {
            """<div class="stat">0 jejak disimpan • Pencarian: ${escapeHtml(config.searchEngine.displayName)}</div>"""
        }

        return """
            <!doctype html>
            <html lang="id">
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1">
              <title>Veil Browser</title>
              <style>
                *{box-sizing:border-box;margin:0;padding:0;-webkit-tap-highlight-color:transparent;}
                body{
                  background:#0B0E14;color:#E5E7EB;
                  font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;
                  min-height:100vh;padding:28px 18px 36px;
                  display:flex;flex-direction:column;align-items:center;
                }
                .hero{text-align:center;margin-top:20px;margin-bottom:22px;}
                .shield{
                  width:58px;height:58px;margin:0 auto 14px;border-radius:16px;
                  background:linear-gradient(135deg,#064E3B,#10B981);
                  display:flex;align-items:center;justify-content:center;
                  box-shadow:0 8px 24px rgba(16,185,129,0.22);
                }
                .shield svg{width:30px;height:30px;fill:#ECFDF5;}
                h1{font-size:22px;font-weight:700;letter-spacing:-0.3px;color:#F9FAFB;}
                .sub{font-size:13px;color:#9CA3AF;margin-top:6px;}
                .stat{
                  margin-top:12px;display:inline-block;padding:6px 12px;
                  border-radius:999px;background:#111827;border:1px solid #1F2937;
                  font-size:12px;color:#34D399;
                }
                .badges{
                  display:flex;flex-wrap:wrap;justify-content:center;gap:8px;
                  margin:16px 0 28px;max-width:360px;
                }
                .badge{
                  font-size:11px;padding:5px 10px;border-radius:8px;font-weight:600;
                  border:1px solid #1F2937;background:#131924;color:#9CA3AF;
                }
                .badge.on{border-color:#065F46;background:#07271E;color:#34D399;}
                .section{width:100%;max-width:440px;}
                .sec-title{
                  font-size:12px;text-transform:uppercase;letter-spacing:0.8px;
                  color:#6B7280;margin-bottom:12px;font-weight:600;
                }
                .bm-grid{display:grid;grid-template-columns:repeat(3,1fr);gap:10px;}
                .bm-card{
                  display:flex;flex-direction:column;align-items:center;text-decoration:none;
                  background:#131924;border:1px solid #1F2937;border-radius:12px;
                  padding:12px 8px;color:#E5E7EB;
                }
                .bm-icon{
                  width:34px;height:34px;border-radius:10px;background:#1E293B;
                  color:#34D399;font-weight:700;font-size:15px;
                  display:flex;align-items:center;justify-content:center;margin-bottom:8px;
                }
                .bm-title{
                  font-size:11px;text-align:center;color:#D1D5DB;
                  overflow:hidden;text-overflow:ellipsis;white-space:nowrap;width:100%;
                }
                .empty{
                  font-size:13px;color:#6B7280;line-height:1.5;
                  background:#111620;border:1px dashed #1F2937;border-radius:12px;padding:16px;
                  text-align:center;
                }
              </style>
            </head>
            <body>
              <div class="hero">
                <div class="shield">
                  <svg viewBox="0 0 24 24"><path d="M12 2L4 5v6.09c0 5.05 3.41 9.76 8 10.91 4.59-1.15 8-5.86 8-10.91V5l-8-3zm-1 14.59L7.41 13 8.83 11.59 11 13.75l4.59-4.58L17 10.59 11 16.59z"/></svg>
                </div>
                <h1>Veil Browser</h1>
                <div class="sub">Super ringan • Tanpa iklan • Privasi total</div>
                $blockedInfo
              </div>
              <div class="badges">$statusBadges</div>
              <div class="section">
                <div class="sec-title">Bookmark Lokal</div>
                $bookmarkCards
              </div>
            </body>
            </html>
        """.trimIndent()
    }

    fun buildHttpsWarningPage(httpUrl: String, reason: String): String {
        val safeUrl = escapeHtml(httpUrl)
        val safeReason = escapeHtml(reason)
        val allowHref = "veil-allow-http://" + httpUrl.removePrefix("http://").removePrefix("HTTP://")
        return """
            <!doctype html>
            <html lang="id">
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width,initial-scale=1">
              <title>Koneksi Tidak Terenkripsi</title>
              <style>
                *{box-sizing:border-box;margin:0;padding:0;}
                body{
                  background:#0B0E14;color:#E5E7EB;
                  font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;
                  padding:32px 20px;display:flex;justify-content:center;
                }
                .card{
                  max-width:440px;width:100%;background:#131924;
                  border:1px solid #7F1D1D;border-radius:16px;padding:24px;
                }
                .tag{
                  display:inline-block;padding:4px 10px;border-radius:999px;
                  background:#450A0A;color:#FCA5A5;font-size:11px;font-weight:700;margin-bottom:14px;
                }
                h1{font-size:19px;color:#F9FAFB;margin-bottom:10px;}
                p{font-size:14px;color:#9CA3AF;line-height:1.55;margin-bottom:12px;word-break:break-word;}
                .url{
                  background:#0B0E14;border:1px solid #1F2937;border-radius:8px;
                  padding:10px;font-family:monospace;font-size:12px;color:#FBBF24;margin-bottom:16px;
                }
                .actions{display:flex;flex-direction:column;gap:10px;margin-top:16px;}
                a.btn{
                  display:block;text-align:center;text-decoration:none;
                  padding:12px 14px;border-radius:10px;font-weight:600;font-size:14px;
                }
                .primary{background:#10B981;color:#052E16;}
                .danger{background:#1F2937;color:#FCA5A5;border:1px solid #7F1D1D;}
              </style>
            </head>
            <body>
              <div class="card">
                <span class="tag">HTTPS-ONLY MODE</span>
                <h1>Situs ini tidak mendukung HTTPS aman</h1>
                <p>Veil Browser mencoba meningkatkan koneksi ke HTTPS tetapi gagal ($safeReason). Membuka HTTP biasa membuat lalu lintas dapat dilihat pihak lain di jaringan.</p>
                <div class="url">$safeUrl</div>
                <div class="actions">
                  <a class="btn primary" href="veil://home">Kembali ke Halaman Aman</a>
                  <a class="btn danger" href="${escapeHtml(allowHref)}">Lanjutkan HTTP untuk situs ini saja (sesi ini)</a>
                </div>
              </div>
            </body>
            </html>
        """.trimIndent()
    }

    private fun badge(label: String, enabled: Boolean): String {
        val cls = if (enabled) "badge on" else "badge"
        val state = if (enabled) "ON" else "OFF"
        return """<span class="$cls">$label: $state</span>"""
    }

    private fun escapeHtml(input: String): String {
        return input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")
    }
}
