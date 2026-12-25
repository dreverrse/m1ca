package com.veil.browser.privacy

/**
 * Lightweight cosmetic ad hiding CSS injected after DOM loads when AdBlock is enabled.
 * Collapses empty ad frames and sticky banners cleanly without hurting page performance.
 */
object CosmeticFilter {

    private const val CSS_RULES =
        "ins.adsbygoogle," +
            ".adsbygoogle," +
            "[id^=\"google_ads_iframe\"]," +
            "[id^=\"div-gpt-ad\"]," +
            "[class*=\"ad-banner\"]," +
            "[class*=\"ad-container\"]," +
            "[class*=\"sponsored-ad\"]," +
            "[data-ad-slot]," +
            "[data-ad-client]," +
            "iframe[src*=\"doubleclick.net\"]," +
            "iframe[src*=\"googlesyndication.com\"]," +
            "iframe[src*=\"taboola.com\"]," +
            "iframe[src*=\"outbrain.com\"]," +
            "iframe[src*=\"mgid.com\"]," +
            ".trc_rbox_container," +
            ".OUTBRAIN," +
            "#taboola-below-article-thumbnails," +
            ".mgbox," +
            ".ad-sticky," +
            ".sticky-ad" +
            "{display:none!important;visibility:hidden!important;height:0!important;min-height:0!important;max-height:0!important;overflow:hidden!important;pointer-events:none!important;}"

    val INJECTION_JS: String = """
        (function(){
          if(document.getElementById('__veil_cosmetic')) return;
          var style = document.createElement('style');
          style.id = '__veil_cosmetic';
          style.textContent = ${quoteJs(CSS_RULES)};
          (document.head || document.documentElement).appendChild(style);
        })();
    """.trimIndent()

    private fun quoteJs(value: String): String {
        val escaped = value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "")
        return "\"$escaped\""
    }
}
