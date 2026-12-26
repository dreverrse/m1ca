package com.m1ca.browser.privacy

/**
 * Click-triggered ad defense: popups, popunders, `target=_blank` buttons and
 * overlays that appear after load.
 *
 * The CSS in CosmeticFilter hides banners that exist in the DOM at render time.
 * This handles the other half: an ad that only exists once you click — a fake
 * "Download" button, an anchor that opens a new window, an inline
 * `onclick="window.open(...)"`, or a fixed-position overlay injected after load.
 *
 * Every removal here is observable: the guard bumps window.__m1caPopupBlocked so
 * the inspect panel can show a count instead of the user wondering why a button
 * did nothing.
 */
object PopupShield {

    /** Host fragments that mark a link as an ad destination on click. */
    private val AD_HOST_MARKERS = listOf(
        "doubleclick", "googlesyndication", "googleadservices", "taboola", "outbrain",
        "popads", "popunder", "mgid", "propeller", "revcontent", "adsterra", "adnxs",
        "criteo", "zedo", "exoclick", "juicyads", "trafficjunk", "onclickads", "clickadu"
    )

    fun buildJs(blockPopups: Boolean, pageHost: String?): String {
        val markers = AD_HOST_MARKERS.joinToString("|") { it }
        val host = (pageHost ?: "").lowercase()
        return """
        (function(){
          if (window.__m1caPopupGuard) return;
          window.__m1caPopupGuard = true;
          window.__m1caPopupBlocked = window.__m1caPopupBlocked || 0;
          var PAGE = '${host}';
          var MARKERS = /($markers)/i;
          function bump(){ window.__m1caPopupBlocked++; }

          // 1. No new windows. Blocked windows are counted, not silently dropped.
          if (${if (blockPopups) "true" else "false"}) {
            try {
              window.open = function(){ bump(); return null; };
              document.open = document.open;
            } catch(e) {}
          }

          // 2. Anchors that open a new window: open them in this tab, or refuse
          //    outright when the destination is an ad host.
          function isAdTarget(href){
            try {
              if (!href) return false;
              var u = new URL(href, location.href);
              if (MARKERS.test(u.hostname)) return true;
              if (u.hostname && PAGE && u.hostname !== PAGE && u.protocol === 'http:') return true;
              return false;
            } catch(e){ return false; }
          }
          function onClick(e){
            var el = e.target;
            while (el && el.nodeName && el.nodeName.toLowerCase() !== 'a') el = el.parentElement;
            if (el && el.getAttribute) {
              var href = el.getAttribute('href') || '';
              if (isAdTarget(href)) {
                e.preventDefault(); e.stopPropagation();
                bump();
                return false;
              }
              if (el.getAttribute('target') === '_blank') {
                e.preventDefault();
                if (href && href !== '#' && href.indexOf('javascript:') !== 0) {
                  try { location.assign(new URL(href, location.href).toString()); } catch(err) {}
                }
                bump();
                return false;
              }
            }
            // 3. Inline onclick="window.open(...)" on any element — a fake button.
            var withOnclick = e.target && e.target.getAttribute && e.target.getAttribute('onclick');
            if (withOnclick && /window\.open|location\.href\s*=\s*['"]https?:/i.test(withOnclick)) {
              var inlineHref = /['"](https?:\/\/[^'"]+)['"]/.exec(withOnclick);
              if (inlineHref && MARKERS.test(inlineHref[1])) {
                e.preventDefault(); e.stopPropagation();
                bump();
                return false;
              }
            }
            return true;
          }
          document.addEventListener('click', onClick, true);

          // 4. Overlays injected after load: fixed, very high z-index, no form inside,
          //    and a class/id that looks like an ad. Login modals are left alone.
          var AD_WORDS = /(ads?|sponsor|promo|popup|interstitial|overlay|banner|push|notification)/i;
          var observer = new MutationObserver(function(muts){
            for (var m = 0; m < muts.length; m++) {
              for (var i = 0; i < muts[m].addedNodes.length; i++) {
                var n = muts[m].addedNodes[i];
                if (!n || n.nodeType !== 1) continue;
                try {
                  var cs = getComputedStyle(n);
                  if (cs.position !== 'fixed' && cs.position !== 'absolute') continue;
                  var z = parseInt(cs.zIndex || '0', 10);
                  if (z < 1000) continue;
                  var tag = (n.className && typeof n.className === 'string' ? n.className : '') + ' ' + (n.id || '');
                  if (!AD_WORDS.test(tag)) continue;
                  if (n.querySelector && n.querySelector('form input[type=password]')) continue;
                  var r = n.getBoundingClientRect();
                  if (r.width * r.height < window.innerWidth * window.innerHeight * 0.25) continue;
                  n.remove(); bump();
                } catch(e2) {}
              }
            }
          });
          observer.observe(document.documentElement || document, { childList: true, subtree: true });

          // 5. beforeunload traps ("Are you sure you want to leave?") are the other
          //    half of the ad-overlay playbook; drop them.
          try { window.onbeforeunload = null; } catch(e) {}
          window.addEventListener('beforeunload', function(ev){ ev.stopImmediatePropagation(); }, true);
        })();
        """.trimIndent()
    }

    /** Read the number of blocked popups/overlays for the inspect panel. */
    const val READ_COUNT_JS: String =
        "(function(){return JSON.stringify({blocked: window.__m1caPopupBlocked || 0});})()"

    /** Does a host look like an ad destination? Used by the gate for click navigations. */
    fun looksLikeAdHost(host: String): Boolean {
        val h = host.lowercase()
        return AD_HOST_MARKERS.any { h.contains(it) }
    }
}
