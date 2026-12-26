package com.m1ca.browser.privacy

/**
 * Streaming ad defense: YouTube's in-stream ads and generic player skips.
 *
 * Why host blocking alone does not work here: YouTube serves the ad from the
 * same origin as the video, so a domain rule cannot separate them. The ad
 * decision travels inside the `youtubei/v1/player` response as `adPlacements`
 * and `playerAds`. Stripping those fields before the page reads them is what
 * actually removes the ad — the player then plays the video unbroken.
 *
 * That patch is done in-page: `window.fetch` and `XMLHttpRequest` are wrapped,
 * the JSON is parsed, the ad fields are deleted, and a fresh Response is handed
 * back. It runs in the page context, so it needs no JS bridge.
 *
 * For other streamers the pattern differs by site:
 *   - a visible Skip / Close control (JW Player, Video.js, Dailymotion)
 *   - an HLS manifest carrying ad segments (fetch-based players)
 *   - SSAI where the ad is the stream (Twitch): nothing in the manifest marks
 *     it, so only the skip button and, failing that, nothing — this is stated
 *     plainly rather than pretended away.
 */
object StreamAdShield {

    private val YOUTUBE_HOSTS = setOf(
        "youtube.com", "m.youtube.com", "music.youtube.com", "youtu.be", "youtube-nocookie.com"
    )

    private val STREAM_HOSTS = setOf(
        "twitch.tv", "player.twitch.tv", "dailymotion.com", "vimeo.com", "vidio.com",
        "metacafe.com", "bitchute.com", "rumble.com", "odysee.com", "streamable.com",
        "ixigua.com", "bilibili.com", "seezis.com", "doodstream.com", "streamtape.com",
        "ok.ru", "vk.com", "facebook.com", "instagram.com"
    )

    fun isYoutube(host: String?): Boolean {
        val h = host?.lowercase()?.removePrefix("www.") ?: return false
        return YOUTUBE_HOSTS.any { h == it || h.endsWith(".$it") }
    }

    fun isStreamHost(host: String?): Boolean {
        val h = host?.lowercase()?.removePrefix("www.") ?: return false
        return STREAM_HOSTS.any { h == it || h.endsWith(".$it") }
    }

    /** Picks what to inject for a host; empty string when the host is not a streamer. */
    fun buildJs(host: String?): String {
        if (isYoutube(host)) return youtubeJs()
        if (isStreamHost(host)) return genericJs()
        return ""
    }

    // -----------------------------------------------------------------------
    // YouTube: strip ad fields from the player response, then skip and speed up
    // -----------------------------------------------------------------------

    fun youtubeJs(): String = """
        (function(){
          if (window.__m1caYtShield) return;
          window.__m1caYtShield = true;
          window.__m1caAdBlocked = window.__m1caAdBlocked || 0;

          var AD_KEYS = ['adPlacements','playerAds','adSlots','adBreakHeartbeatParams','adParams'];

          function stripAdFields(obj, depth){
            if (!obj || typeof obj !== 'object' || depth > 4) return false;
            var hit = false;
            for (var i = 0; i < AD_KEYS.length; i++) {
              if (AD_KEYS[i] in obj) { try { delete obj[AD_KEYS[i]]; hit = true; } catch (e) {} }
            }
            if (obj.playerResponse) { if (stripAdFields(obj.playerResponse, depth + 1)) hit = true; }
            if (obj.response && obj.response.playerResponse) { if (stripAdFields(obj.response.playerResponse, depth + 1)) hit = true; }
            if (obj.adParams) { try { delete obj.adParams; hit = true; } catch (e) {} }
            return hit;
          }

          function isPlayerCall(url){
            return typeof url === 'string' && (url.indexOf('/youtubei/v1/player') >= 0 || url.indexOf('/youtubei/v1/next') >= 0);
          }

          var origFetch = window.fetch;
          if (origFetch) {
            window.fetch = function(input, init){
              var url = (typeof input === 'string') ? input : (input && input.url) || '';
              var p = origFetch.apply(this, arguments);
              if (!isPlayerCall(url)) return p;
              return p.then(function(res){
                return res.clone().json().then(function(json){
                  if (stripAdFields(json, 0)) {
                    window.__m1caAdBlocked++;
                    return new Response(JSON.stringify(json), {
                      status: res.status, statusText: res.statusText,
                      headers: {'Content-Type': 'application/json'}
                    });
                  }
                  return res;
                }).catch(function(){ return res; });
              });
            };
          }

          var origOpen = XMLHttpRequest.prototype.open;
          var origSend = XMLHttpRequest.prototype.send;
          XMLHttpRequest.prototype.open = function(m, u){ this.__m1caUrl = u; return origOpen.apply(this, arguments); };
          XMLHttpRequest.prototype.send = function(){
            var xhr = this;
            if (isPlayerCall(xhr.__m1caUrl)) {
              xhr.addEventListener('load', function(){
                try {
                  var json = JSON.parse(xhr.responseText);
                  if (stripAdFields(json, 0)) {
                    window.__m1caAdBlocked++;
                    var patched = JSON.stringify(json);
                    Object.defineProperty(xhr, 'responseText', { value: patched, configurable: true });
                    Object.defineProperty(xhr, 'response', { value: patched, configurable: true });
                  }
                } catch (e) {}
              });
            }
            return origSend.apply(this, arguments);
          };

          var SKIP = '.ytp-skip-ad-button, .ytp-ad-skip-button, .ytp-ad-skip-button-modern, .ytp-ad-overlay-close-button, .ytp-ad-overlay-close-container button';
          function tick(){
            var btn = document.querySelector(SKIP);
            if (btn) { try { btn.click(); window.__m1caAdBlocked++; } catch (e) {} }
            var v = document.querySelector('video');
            var adShowing = document.querySelector('.ad-showing, .ad-interrupting');
            if (v && adShowing) {
              try {
                if (isFinite(v.duration) && v.duration > 0) v.currentTime = v.duration;
                v.muted = true;
                v.playbackRate = 16;
              } catch (e) {}
            } else if (v && v.playbackRate === 16) {
              try { v.playbackRate = 1; v.muted = false; } catch (e) {}
            }
          }
          setInterval(tick, 400);
          document.addEventListener('click', tick, true);
        })();
    """.trimIndent()

    // -----------------------------------------------------------------------
    // Other streamers: skip buttons, close controls, HLS ad segment filtering
    // -----------------------------------------------------------------------

    fun genericJs(): String = """
        (function(){
          if (window.__m1caStreamShield) return;
          window.__m1caStreamShield = true;
          window.__m1caAdBlocked = window.__m1caAdBlocked || 0;

          var SKIP = [
            'button[aria-label*="Skip"]', 'button[aria-label*="Lewati"]',
            '[class*="skip-ad"]', '[class*="SkipAd"]', '[class*="skipAd"]',
            '.jw-skip', '.vjs-skip', '.videoAdUiSkipButton',
            '[class*="adOverlay"] button', '[class*="ad-overlay"] button',
            '[class*="Countdown"] button', '[class*="adCountdown"]',
            '.dailymotion-skip', '[data-role="skip-button"]'
          ].join(',');

          function tick(){
            var btn = document.querySelector(SKIP);
            if (btn) {
              try {
                var r = btn.getBoundingClientRect();
                if (r.width > 0 && r.height > 0) { btn.click(); window.__m1caAdBlocked++; }
              } catch (e) {}
            }
            // speeding a running ad: player marks the ad container
            var v = document.querySelector('video');
            var adBox = document.querySelector('[class*="ad-playing"], [class*="adPlaying"], [class*="isAd"], .ad-interrupting');
            if (v && adBox) {
              try {
                if (isFinite(v.duration) && v.duration > 0) v.currentTime = v.duration;
                v.muted = true;
              } catch (e) {}
            }
          }
          setInterval(tick, 600);
          document.addEventListener('click', tick, true);

          // HLS manifest filtering for fetch/XHR based players.
          var AD_SEGMENT = /(\/ads?\/|ad_?segment|adpod|preroll|midroll|stitched|ad-?break|promo)/i;
          function filterManifest(text){
            if (typeof text !== 'string' || text.indexOf('#EXTM3U') !== 0) return text;
            var lines = text.split('\n');
            var out = [];
            var dropped = 0;
            for (var i = 0; i < lines.length; i++) {
              var line = lines[i];
              if (line.charAt(0) === '#' || line.indexOf(AD_SEGMENT) < 0) { out.push(line); continue; }
              // segment URI looks like an ad: drop it and the preceding EXTINF
              if (out.length && out[out.length - 1].indexOf('#EXTINF') === 0) out.pop();
              dropped++;
            }
            if (dropped > 0) window.__m1caAdBlocked += dropped;
            return out.join('\n');
          }

          var origFetch = window.fetch;
          if (origFetch) {
            window.fetch = function(input, init){
              var url = (typeof input === 'string') ? input : (input && input.url) || '';
              var p = origFetch.apply(this, arguments);
              if (url.indexOf('.m3u8') < 0) return p;
              return p.then(function(res){
                return res.clone().text().then(function(text){
                  var filtered = filterManifest(text);
                  if (filtered === text) return res;
                  return new Response(filtered, {
                    status: res.status, statusText: res.statusText,
                    headers: {'Content-Type': 'application/vnd.apple.mpegurl'}
                  });
                }).catch(function(){ return res; });
              });
            };
          }

          var origOpen = XMLHttpRequest.prototype.open;
          var origSend = XMLHttpRequest.prototype.send;
          XMLHttpRequest.prototype.open = function(m, u){ this.__m1caUrl = u; return origOpen.apply(this, arguments); };
          XMLHttpRequest.prototype.send = function(){
            var xhr = this;
            if (typeof xhr.__m1caUrl === 'string' && xhr.__m1caUrl.indexOf('.m3u8') >= 0) {
              xhr.addEventListener('load', function(){
                try {
                  var filtered = filterManifest(xhr.responseText);
                  if (filtered !== xhr.responseText) {
                    Object.defineProperty(xhr, 'responseText', { value: filtered, configurable: true });
                    Object.defineProperty(xhr, 'response', { value: filtered, configurable: true });
                  }
                } catch (e) {}
              });
            }
            return origSend.apply(this, arguments);
          };
        })();
    """.trimIndent()

    /** Count of ads removed in this page (player responses + skipped buttons + dropped segments). */
    const val READ_COUNT_JS: String =
        "(function(){return JSON.stringify({blocked: window.__m1caAdBlocked || 0});})()"
}