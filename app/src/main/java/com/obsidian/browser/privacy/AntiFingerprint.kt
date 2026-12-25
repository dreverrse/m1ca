package com.obsidian.browser.privacy

import java.security.SecureRandom

object AntiFingerprint {

    const val GENERIC_MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    const val GENERIC_DESKTOP_UA =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    @Volatile
    private var sessionNoiseSeed: Int = SecureRandom().nextInt(3) + 1

    fun rotateSessionSeed() {
        sessionNoiseSeed = SecureRandom().nextInt(3) + 1
    }

    fun privacyHeaders(httpsOnly: Boolean): Map<String, String> {
        val headers = LinkedHashMap<String, String>(4)
        headers["DNT"] = "1"
        headers["Sec-GPC"] = "1"
        if (httpsOnly) headers["Upgrade-Insecure-Requests"] = "1"
        return headers
    }

    fun buildShieldScript(antiFingerprint: Boolean, blockPopups: Boolean): String {
        if (!antiFingerprint && !blockPopups) return ""
        val seed = sessionNoiseSeed
        val sb = StringBuilder(1600)
        sb.append("(function(){'use strict';if(window.__obsidianShield)return;window.__obsidianShield=true;")

        if (antiFingerprint) {
            sb.append(
                """
                try{
                  var def=function(o,p,v){try{Object.defineProperty(o,p,{get:function(){return v;},configurable:true});}catch(e){}};
                  def(navigator,'doNotTrack','1');
                  def(navigator,'globalPrivacyControl',true);
                  def(navigator,'hardwareConcurrency',4);
                  def(navigator,'deviceMemory',4);
                  def(navigator,'webdriver',false);
                  if(navigator.getBattery){navigator.getBattery=function(){return Promise.reject(new Error('Blocked'));};}
                  if(navigator.sendBeacon){navigator.sendBeacon=function(){return true;};}
                  var blockRtc=function(){throw new Error('WebRTC disabled by Liquid Obsidian');};
                  if('RTCPeerConnection' in window){window.RTCPeerConnection=blockRtc;}
                  if('webkitRTCPeerConnection' in window){window.webkitRTCPeerConnection=blockRtc;}
                  if('mozRTCPeerConnection' in window){window.mozRTCPeerConnection=blockRtc;}
                  var noise=$seed;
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
        if (blockPopups) {
            sb.append("try{window.open=function(){return null;};}catch(e){}")
        }
        sb.append("})();")
        return sb.toString()
    }
}
