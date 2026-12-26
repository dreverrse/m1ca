package com.m1ca.browser.privacy

import java.security.SecureRandom

object AntiFingerprint {

    const val GENERIC_MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    const val GENERIC_DESKTOP_UA =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    @Volatile
    private var sessionNoiseSeed: Int = SecureRandom().nextInt(255) + 1

    /**
     * Per-session core count drawn from the realistic Android distribution rather
     * than pinned to 4. A constant value across every install is itself a
     * fingerprint — the cluster "all m1ca users have 4 cores" is trivial to spot.
     */
    @Volatile
    private var spoofedCores: Int = pickCores()

    @Volatile
    private var spoofedMemory: Int = pickMemory()

    private fun pickCores(): Int {
        val rnd = SecureRandom().nextInt(100)
        return when {
            rnd < 35 -> 8
            rnd < 70 -> 6
            rnd < 92 -> 4
            else -> 2
        }
    }

    private fun pickMemory(): Int {
        val rnd = SecureRandom().nextInt(100)
        return when {
            rnd < 40 -> 8
            rnd < 85 -> 4
            else -> 2
        }
    }

    fun rotateSessionSeed() {
        sessionNoiseSeed = SecureRandom().nextInt(255) + 1
        spoofedCores = pickCores()
        spoofedMemory = pickMemory()
    }

    fun privacyHeaders(httpsOnly: Boolean): Map<String, String> {
        val headers = LinkedHashMap<String, String>(4)
        headers["DNT"] = "1"
        headers["Sec-GPC"] = "1"
        if (httpsOnly) headers["Upgrade-Insecure-Requests"] = "1"
        return headers
    }

    fun buildShieldScript(antiFingerprint: Boolean, blockPopups: Boolean, tabSalt: Int = 0): String {
        if (!antiFingerprint && !blockPopups) return ""
        val seed = if (tabSalt != 0) ((sessionNoiseSeed xor tabSalt) and 0xFF).coerceAtLeast(1) else sessionNoiseSeed
        val cores = spoofedCores
        val memory = spoofedMemory
        val sb = StringBuilder(1800)
        sb.append("(function(){'use strict';if(window.__m1caShield)return;window.__m1caShield=true;")
        if (antiFingerprint) {
            sb.append(
                """
                try{
                  var def=function(o,p,v){try{Object.defineProperty(o,p,{get:function(){return v;},configurable:true});}catch(e){}};
                  def(navigator,'doNotTrack','1');
                  def(navigator,'globalPrivacyControl',true);
                  def(navigator,'hardwareConcurrency',$cores);
                  def(navigator,'deviceMemory',$memory);
                  def(navigator,'webdriver',false);
                  if(navigator.getBattery){navigator.getBattery=function(){return Promise.reject(new Error('Blocked'));};}
                  if(navigator.sendBeacon){navigator.sendBeacon=function(){return true;};}
                  var blockRtc=function(){throw new Error('WebRTC disabled by m1ca');};
                  if('RTCPeerConnection' in window){window.RTCPeerConnection=blockRtc;}
                  if('webkitRTCPeerConnection' in window){window.webkitRTCPeerConnection=blockRtc;}
                  if('mozRTCPeerConnection' in window){window.mozRTCPeerConnection=blockRtc;}
                  var baseNoise=$seed;
                  var originSalt=0;
                  try{var o=(location.origin||'');for(var oi=0;oi<o.length;oi++){originSalt=(originSalt*31+o.charCodeAt(oi))|0;}}catch(e){}
                  var noise=(baseNoise^(originSalt&255))||1;
                  var origGet=CanvasRenderingContext2D.prototype.getImageData;
                  CanvasRenderingContext2D.prototype.getImageData=function(x,y,w,h){
                    var img=origGet.apply(this,arguments);
                    try{if(img&&img.data&&img.data.length>=4){img.data[0]=(img.data[0]+noise)&255;}}catch(e){}
                    return img;
                  };
                  var origUrl=HTMLCanvasElement.prototype.toDataURL;
                  HTMLCanvasElement.prototype.toDataURL=function(){
                    try{
                      var ctx=this.getContext('2d');
                      if(ctx&&this.width>0&&this.height>0){
                        var px=origGet.call(ctx,0,0,1,1);
                        px.data[0]=(px.data[0]^noise)&255;
                        ctx.putImageData(px,0,0);
                      }
                    }catch(e){}
                    return origUrl.apply(this,arguments);
                  };
                  var patchGl=function(proto){
                    if(!proto||!proto.getParameter)return;
                    var o=proto.getParameter;
                    proto.getParameter=function(p){
                      if(p===37445)return 'Generic Vendor';
                      if(p===37446)return 'Generic Renderer';
                      return o.apply(this,arguments);
                    };
                  };
                  if(window.WebGLRenderingContext)patchGl(WebGLRenderingContext.prototype);
                  if(window.WebGL2RenderingContext)patchGl(WebGL2RenderingContext.prototype);
                }catch(e){}
                """.trimIndent()
            )
        }
        if (blockPopups) sb.append("try{window.open=function(){return null;};}catch(e){}")
        sb.append("})();")
        return sb.toString()
    }
}
