package com.m1ca.browser.privacy

/**
 * Inspect mode: element picker, console capture, network rows.
 *
 * Everything here is JS injected through evaluateJavascript and read back from a
 * window-scoped variable — no addJavascriptInterface bridge, which is the single
 * largest attack surface a hand-rolled browser can add and this app never had.
 *
 * The network panel is not a DevTools network tab and does not pretend to be:
 * it reads AuditLog entries tagged with the tab id, so it shows what the gate
 * decided (allowed / blocked / upgraded / rule) and not response sizes or
 * headers — those belong to the WebView and are never exposed to the app.
 */
object PageInspector {

    /** Tap-to-inspect overlay. Stores the picked element in window.__m1caInspect. */
    fun elementPickerJs(): String = """
        (function(){
          if (window.__m1caPickActive) return 'already';
          window.__m1caPickActive = true;
          var box = document.createElement('div');
          box.id = '__m1ca_pick_box';
          box.style.cssText = 'position:fixed;z-index:2147483647;pointer-events:none;border:2px solid #0A84FF;background:rgba(10,132,255,0.12);border-radius:3px;transition:all .05s linear';
          document.documentElement.appendChild(box);
          function info(el){
            var r = el.getBoundingClientRect();
            var path = [];
            var n = el;
            while (n && n.nodeType === 1 && path.length < 8) {
              var seg = n.tagName.toLowerCase();
              if (n.id) seg += '#' + n.id;
              else if (n.classList && n.classList.length) seg += '.' + Array.prototype.slice.call(n.classList, 0, 2).join('.');
              path.unshift(seg);
              n = n.parentElement;
            }
            var cs = getComputedStyle(el);
            return {
              tag: el.tagName.toLowerCase(),
              id: el.id || '',
              classes: (el.className && typeof el.className === 'string') ? el.className : '',
              width: Math.round(r.width), height: Math.round(r.height),
              top: Math.round(r.top), left: Math.round(r.left),
              position: cs.position, display: cs.display, zIndex: cs.zIndex,
              fontSize: cs.fontSize, color: cs.color, background: cs.backgroundColor,
              text: (el.innerText || '').slice(0, 160),
              src: el.getAttribute && (el.getAttribute('src') || el.getAttribute('href') || '') || '',
              path: path.join(' > ')
            };
          }
          function move(e){
            var el = e.target;
            if (!el || el === box) return;
            var r = el.getBoundingClientRect();
            box.style.top = r.top + 'px'; box.style.left = r.left + 'px';
            box.style.width = r.width + 'px'; box.style.height = r.height + 'px';
          }
          function click(e){
            e.preventDefault(); e.stopPropagation();
            var el = e.target;
            try { window.__m1caInspect = info(el); } catch (err) {}
            cleanup();
            return false;
          }
          function cleanup(){
            window.__m1caPickActive = false;
            document.removeEventListener('mousemove', move, true);
            document.removeEventListener('click', click, true);
            if (box.parentNode) box.parentNode.removeChild(box);
          }
          window.__m1caPickStop = cleanup;
          document.addEventListener('mousemove', move, true);
          document.addEventListener('click', click, true);
          return 'armed';
        })();
    """.trimIndent()

    const val DISABLE_PICKER_JS: String =
        "(function(){try{if(window.__m1caPickStop)window.__m1caPickStop();}catch(e){}})()"

    /** Reads and clears the last picked element as a JSON string, or "" when none. */
    const val READ_PICK_JS: String =
        "(function(){var r=window.__m1caInspect||null;window.__m1caInspect=null;return r?JSON.stringify(r):'';})()"

    /** Captures console output and uncaught errors into a bounded array. */
    const val CONSOLE_CAPTURE_JS: String =
        "(function(){if(window.__m1caConsoleHooked)return;window.__m1caConsoleHooked=true;" +
            "window.__m1caConsole=[];" +
            "function push(level,args){try{window.__m1caConsole.push({level:level,msg:Array.prototype.map.call(args,function(a){try{return typeof a==='string'?a:JSON.stringify(a);}catch(e){return String(a);}}).join(' ').slice(0,500),time:Date.now()});if(window.__m1caConsole.length>200)window.__m1caConsole.shift();}catch(e){}}" +
            "['log','info','warn','error','debug'].forEach(function(l){var orig=console[l];console[l]=function(){push(l,arguments);if(orig)orig.apply(console,arguments);};});" +
            "window.addEventListener('error',function(e){push('error',[e.message||'error'].concat(e.filename?[e.filename+':'+e.lineno]:[]));});" +
            "window.addEventListener('unhandledrejection',function(e){push('error',['unhandled rejection: '+String(e.reason)]);});" +
            "})()"

    const val READ_CONSOLE_JS: String =
        "(function(){return JSON.stringify(window.__m1caConsole||[]);})()"

    const val CLEAR_CONSOLE_JS: String = "window.__m1caConsole=[];"

    /** JS executed in the page for the console REPL; wraps the expression for a string result. */
    fun replJs(expression: String): String {
        val escaped = expression.replace("\\", "\\\\").replace("'", "\\'").replace("\n", " ")
        return "(function(){try{var v=(0,eval)('$escaped');return (typeof v==='string')?v:JSON.stringify(v);}catch(e){return 'Error: '+e.message;}})()"
    }

    /** Gate decisions recorded for one tab — the network panel's rows. */
    fun networkRows(tabId: String): List<AuditLog.Entry> =
        AuditLog.snapshot().filter { it.tabId == tabId }

    /** Compact network summary for a tab: "34 requests, 12 blocked, 3 upgraded". */
    fun networkSummary(tabId: String): String {
        val rows = networkRows(tabId)
        if (rows.isEmpty()) return "No requests recorded for this tab."
        val blocked = rows.count { it.decision == "block" }
        val upgraded = rows.count { it.decision == "upgrade" }
        return "${rows.size} requests, $blocked blocked, $upgraded upgraded"
    }
}