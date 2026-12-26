package com.m1ca.browser.privacy

/**
 * In-page login helpers. No JS bridge: these run through evaluateJavascript and
 * report through window variables the controller polls.
 *
 *   DETECT_JS          tells the controller whether this page has a password field
 *   CAPTURE_SUBMIT_JS  records the values at submit/button click into window.__m1caLoginCapture
 *   READ_CAPTURE_JS    returns that capture as a JSON string
 *   fillJs(u, p)       sets username + password with native setters so React/Vue notice
 */
object LoginFormJs {

    const val DETECT_JS: String = """
        (function(){
          var pw = document.querySelector('input[type=password]');
          return JSON.stringify({hasPassword: !!pw});
        })();
    """.trimIndent()

    const val CAPTURE_SUBMIT_JS: String = """
        (function(){
          if (window.__m1caLoginCaptureHook) return;
          window.__m1caLoginCaptureHook = true;
          function grab(){
            var pws = document.querySelectorAll('input[type=password]');
            if (!pws.length) return;
            var pw = pws[0];
            var form = pw.form || document;
            var inputs = form.querySelectorAll('input');
            var userVal = '';
            for (var i = 0; i < inputs.length; i++) {
              var t = (inputs[i].type || '').toLowerCase();
              if (t === 'email' || t === 'text' || t === 'tel') { userVal = inputs[i].value || ''; break; }
            }
            var pwVal = pw.value || '';
            if (!pwVal) return;
            window.__m1caLoginCapture = JSON.stringify({
              host: location.hostname, username: userVal, password: pwVal, at: Date.now()
            });
          }
          document.addEventListener('submit', grab, true);
          document.addEventListener('click', function(e){
            var b = e.target;
            if (!b) return;
            var tag = (b.tagName || '').toLowerCase();
            if (b.type === 'submit' || tag === 'button') grab();
          }, true);
        })();
    """.trimIndent()

    const val READ_CAPTURE_JS: String = "(function(){return window.__m1caLoginCapture || '';})()"

    const val CLEAR_CAPTURE_JS: String = "(function(){window.__m1caLoginCapture = null;})()"

    fun fillJs(username: String, password: String): String {
        val u = jsString(username)
        val p = jsString(password)
        return """
            (function(){
              var pw = document.querySelector('input[type=password]');
              if (!pw) return 'no-password-field';
              var form = pw.form || document;
              var inputs = form.querySelectorAll('input');
              var user = null;
              for (var i = 0; i < inputs.length; i++) {
                var t = (inputs[i].type || '').toLowerCase();
                if (t === 'email' || t === 'text' || t === 'tel') { user = inputs[i]; break; }
              }
              function set(el, v){
                if (!el) return;
                var desc = Object.getOwnPropertyDescriptor(Object.getPrototypeOf(el), 'value');
                if (desc && desc.set) desc.set.call(el, v); else el.value = v;
                el.dispatchEvent(new Event('input', {bubbles:true}));
                el.dispatchEvent(new Event('change', {bubbles:true}));
              }
              set(user, $u);
              set(pw, $p);
              return 'filled';
            })();
        """.trimIndent()
    }

    private fun jsString(s: String): String =
        "'" + s.replace("\\", "\\\\").replace("'", "\\'").replace("\n", "\\n").replace("\r", "") + "'"
}
