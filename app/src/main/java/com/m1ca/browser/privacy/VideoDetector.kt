package com.m1ca.browser.privacy

/**
 * Playable-media detection: finds a video URL on the page so the UI can offer
 * "Download video".
 *
 * Two sources, because sites differ:
 *   - DOM scan: <video src>, <video><source src>, and the active `currentSrc`.
 *     Catches players that mount a file URL directly.
 *   - fetch/XHR hook: any request whose path ends in .mp4/.m3u8/.webm/.mpd.
 *     Catches players that stream segments and never put the URL in the DOM.
 *
 * `blob:` URLs are skipped — they point at an in-memory MediaSource, not a file
 * the downloader could fetch. Segment URLs (.ts) are skipped for the same reason:
 * one segment is not the video. An .m3u8 is offered as-is (the playlist), with
 * the caveat stated in the contract that a raw playlist is not a muxed file.
 */
object VideoDetector {

    private val MEDIA_EXTENSIONS = listOf(".mp4", ".m3u8", ".webm", ".mpd", ".mov")

    /** True for a media URL we can offer for download. */
    fun looksLikeMedia(url: String): Boolean {
        if (url.isEmpty()) return false
        if (url.startsWith("blob:", true) || url.startsWith("data:", true)) return false
        val path = url.substringBefore('?').substringBefore('#').lowercase()
        return MEDIA_EXTENSIONS.any { path.endsWith(it) }
    }

    /** Installs the DOM scan + fetch/XHR hook; idempotent per page. */
    fun scanJs(): String = """
        (function(){
          if (window.__m1caVideoScan) return;
          window.__m1caVideoScan = true;
          window.__m1caVideos = [];
          function add(u){
            if (!u || typeof u !== 'string') return;
            if (u.indexOf('blob:') === 0 || u.indexOf('data:') === 0) return;
            if (!/\.(mp4|m3u8|webm|mpd|mov)(\?|#|$)/i.test(u)) return;
            if (window.__m1caVideos.indexOf(u) === -1) window.__m1caVideos.push(u);
          }
          function scan(){
            var vids = document.querySelectorAll('video');
            for (var i = 0; i < vids.length; i++) {
              var v = vids[i];
              try { if (v.currentSrc) add(v.currentSrc); if (v.src) add(v.src); } catch (e) {}
              var ss = v.querySelectorAll ? v.querySelectorAll('source') : [];
              for (var j = 0; j < ss.length; j++) add(ss[j].src);
            }
          }
          var origFetch = window.fetch;
          if (origFetch) {
            window.fetch = function(input){
              var url = (typeof input === 'string') ? input : (input && input.url) || '';
              add(url);
              return origFetch.apply(this, arguments);
            };
          }
          var origOpen = XMLHttpRequest.prototype.open;
          XMLHttpRequest.prototype.open = function(m, u){
            add(u);
            return origOpen.apply(this, arguments);
          };
          scan();
          setInterval(scan, 1500);
        })();
    """.trimIndent()

    /** Reads collected URLs as a JSON array string. */
    const val READ_FOUND_JS: String =
        "(function(){return JSON.stringify(window.__m1caVideos || []);})()"
}
