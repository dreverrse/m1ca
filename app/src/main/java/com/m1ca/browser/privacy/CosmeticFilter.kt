package com.m1ca.browser.privacy

import com.m1ca.browser.nativecore.M1caRustCore

object CosmeticFilter {

    const val CSS_RULES =
        "ins.adsbygoogle,.adsbygoogle,[id^=\"google_ads_iframe\"],[id^=\"div-gpt-ad\"]," +
            "[class*=\"ad-banner\"],[class*=\"ad-container\"],[class*=\"sponsored-ad\"]," +
            "[data-ad-slot],[data-ad-client],iframe[src*=\"doubleclick.net\"]," +
            "iframe[src*=\"googlesyndication.com\"],iframe[src*=\"taboola.com\"]," +
            "iframe[src*=\"outbrain.com\"],iframe[src*=\"mgid.com\"]," +
            ".trc_rbox_container,.OUTBRAIN,#taboola-below-article-thumbnails,.mgbox," +
            ".ad-sticky,.sticky-ad" +
            "{display:none!important;visibility:hidden!important;height:0!important;" +
            "min-height:0!important;max-height:0!important;overflow:hidden!important;pointer-events:none!important;}"

    val INJECTION_JS: String = """
        (function(){
          if(document.getElementById('__m1ca_cosmetic')) return;
          var style = document.createElement('style');
          style.id = '__m1ca_cosmetic';
          style.textContent = ${quoteJs(CSS_RULES)};
          (document.head || document.documentElement).appendChild(style);
        })();
    """.trimIndent()

    /**
     * Builds the per-host injection. Rule matching happens in Rust over the site's
     * own rules; the Kotlin CSS_RULES block is the fallback when the native engine
     * is unavailable or the host has no specific rules.
     */
    fun injectionJsForHost(host: String?, rulesBlob: String): String {
        val css = cssForHost(host, rulesBlob)
        return """
            (function(){
              if(document.getElementById('__m1ca_cosmetic')) return;
              var style = document.createElement('style');
              style.id = '__m1ca_cosmetic';
              style.textContent = ${quoteJs(css)};
              (document.head || document.documentElement).appendChild(style);
            })();
        """.trimIndent()
    }

    fun cssForHost(host: String?, rulesBlob: String): String {
        if (!host.isNullOrBlank()) {
            val native = M1caRustCore.cosmeticCss(host, rulesBlob)
            if (!native.isNullOrBlank()) return native
        }
        return "$CSS_RULES{display:none!important;visibility:hidden!important;height:0!important;" +
            "min-height:0!important;max-height:0!important;overflow:hidden!important;pointer-events:none!important;}"
    }

    /**
     * Smart Web Dark Mode: gently darkens bright white webpages while preserving photos & videos.
     */
    val SMART_DARK_ENABLE_JS: String = """
        (function(){
          if(document.getElementById('__m1ca_dark')) return;
          var s = document.createElement('style');
          s.id = '__m1ca_dark';
          s.textContent = 'html{filter:invert(0.92) hue-rotate(180deg)!important;background:#111214!important;}img,video,picture,canvas,svg,iframe{filter:invert(1) hue-rotate(180deg)!important;}';
          (document.head || document.documentElement).appendChild(s);
        })();
    """.trimIndent()

    val SMART_DARK_DISABLE_JS: String = """
        (function(){
          var s = document.getElementById('__m1ca_dark');
          if(s) s.remove();
        })();
    """.trimIndent()

    val ELEMENT_ZAPPER_ENABLE_JS: String = """
        (function(){
          if(window.__m1caZapHandler) return;
          window.__m1caZapHandler = function(e){
            if(!e.target || e.target === document.body || e.target === document.documentElement) return;
            e.preventDefault();
            e.stopPropagation();
            var el = e.target;
            el.style.outline = '2px solid #60A5FA';
            el.style.transition = 'opacity 160ms ease, transform 160ms ease';
            el.style.opacity = '0';
            el.style.transform = 'scale(0.96)';
            setTimeout(function(){ try{ el.remove(); }catch(err){} }, 160);
          };
          document.addEventListener('click', window.__m1caZapHandler, true);
        })();
    """.trimIndent()

    val ELEMENT_ZAPPER_DISABLE_JS: String = """
        (function(){
          if(window.__m1caZapHandler){
            document.removeEventListener('click', window.__m1caZapHandler, true);
            window.__m1caZapHandler = null;
          }
        })();
    """.trimIndent()

    private fun quoteJs(value: String): String {
        val escaped = value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "")
        return "\"$escaped\""
    }
}
