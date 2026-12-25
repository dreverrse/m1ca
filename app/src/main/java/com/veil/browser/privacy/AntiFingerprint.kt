package com.veil.browser.privacy

import java.security.SecureRandom

/**
 * Generic reduced User-Agents and lightweight anti-fingerprinting / anti-WebRTC-leak JS shield.
 */
object AntiFingerprint {

    // Generic reduced Chrome Mobile UA (hides actual Android device model, OEM, and build ID)
    const val GENERIC_MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    // Generic Linux Desktop Chrome UA for Desktop Mode
    const val GENERIC_DESKTOP_UA =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    // Per-session deterministic tiny canvas noise seed (regenerated on every app launch / burn)
    @Volatile
    private var sessionNoiseSeed: Int = SecureRandom().nextInt(3) + 1

    fun rotateSessionSeed() {
        sessionNoiseSeed = SecureRandom().nextInt(3) + 1
    }

    fun privacyHeaders(httpsOnly: Boolean): Map<String, String> {
        val headers = LinkedHashMap<String, String>(4)
        headers["DNT"] = "1"
        headers["Sec-GPC"] = "1"
        if (httpsOnly) {
            headers["Upgrade-Insecure-Requests"] = "1"
        }
        return headers
    }

    /**
     * Generates a compact, non-breaking anti-fingerprinting script.
     * - Advertises DNT & Global Privacy Control
     * - Normalizes hardwareConcurrency, deviceMemory, languages
     * - Disables Battery API, sendBeacon tracking, and WebRTC local IP leaks
     * - Applies minimal per-session noise to Canvas readback & normalizes WebGL vendor/renderer
     * - Optionally blocks JS window.open popups
     */
    fun buildShieldScript(antiFingerprint: Boolean, blockPopups: Boolean): String {
        if (!antiFingerprint && !blockPopups) return ""
        val seed = sessionNoiseSeed
        val sb = StringBuilder(1600)
        sb.append("(function(){'use strict';if(window.__veilShielded)return;window.__veilShielded=true;")

        if (antiFingerprint) {
            sb.append(
                """
                try{
                  var def=function(obj,prop,val){
                    try{Object.defineProperty(obj,prop,{get:function(){return val;},configurable:true});}catch(e){}
                  };
                  def(navigator,'doNotTrack','1');
                  def(navigator,'globalPrivacyControl',true);
                  def(navigator,'hardwareConcurrency',4);
                  def(navigator,'deviceMemory',4);
                  def(navigator,'webdriver',false);
                  if(navigator.getBattery){
                    navigator.getBattery=function(){return Promise.reject(new Error('Blocked'));};
                  }
                  if(navigator.sendBeacon){
                    navigator.sendBeacon=function(){return true;};
                  }
                  // Prevent WebRTC local/public IP leaks
                  var blockRtc=function(){throw new Error('WebRTC disabled by Veil Privacy Shield');};
                  if('RTCPeerConnection' in window){window.RTCPeerConnection=blockRtc;}
                  if('webkitRTCPeerConnection' in window){window.webkitRTCPeerConnection=blockRtc;}
                  if('mozRTCPeerConnection' in window){window.mozRTCPeerConnection=blockRtc;}
                  // Subtle per-session canvas readback perturbation to defeat passive canvas fingerprinting
                  var noise=$seed;
                  var origGetImageData=CanvasRenderingContext2D.prototype.getImageData;
                  CanvasRenderingContext2D.prototype.getImageData=function(x,y,w,h){
                    var img=origGetImageData.apply(this,arguments);
                    try{
                      if(img&&img.data&&img.data.length>=4){
                        img.data[0]=(img.data[0]+noise)&255;
                      }
                    }catch(e){}
                    return img;
                  };
                  var origToDataURL=HTMLCanvasElement.prototype.toDataURL;
                  HTMLCanvasElement.prototype.toDataURL=function(){
                    try{
                      var ctx=this.getContext('2d');
                      if(ctx&&this.width>0&&this.height>0){
                        var px=origGetImageData.call(ctx,0,0,1,1);
                        px.data[0]=(px.data[0]^noise)&255;
                        ctx.putImageData(px,0,0);
                      }
                    }catch(e){}
                    return origToDataURL.apply(this,arguments);
                  };
                  // Normalize WebGL renderer/vendor strings
                  var patchWebGL=function(proto){
                    if(!proto||!proto.getParameter)return;
                    var orig=proto.getParameter;
                    proto.getParameter=function(p){
                      if(p===37445)return 'Generic Vendor';
                      if(p===37446)return 'Generic Renderer';
                      return orig.apply(this,arguments);
                    };
                  };
                  if(window.WebGLRenderingContext)patchWebGL(WebGLRenderingContext.prototype);
                  if(window.WebGL2RenderingContext)patchWebGL(WebGL2RenderingContext.prototype);
                }catch(e){}
                """.trimIndent()
            )
        }

        if (blockPopups) {
            sb.append(
                """
                try{
                  window.open=function(){return null;};
                }catch(e){}
                """.trimIndent()
            )
        }

        sb.append("})();")
        return sb.toString()
    }
}
