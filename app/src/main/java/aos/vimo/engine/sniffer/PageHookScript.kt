// language: Kotlin, file: PageHookScript.kt, target: Android (minSdk 24), Kotlin 2.x
package aos.vimo.engine.sniffer

/**
 * The injected page hook — Kotlin port of VidMate's JHK hook (`aauJ/aaar.java`).
 * It monkey-patches XHR / fetch / form.submit in every frame and reports:
 *   - non-GET request URLs + bodies (POST API calls the page makes, e.g. play-url endpoints)
 *   - media element sources (<video>/<source>) and media-looking links found in the DOM
 *
 * The Android bridge object must be registered as `JHK`.
 */
object PageHookScript {

    const val BRIDGE_NAME = "JHK"

    val JS: String = """
(function () {
  if (window.__vf_hooked) return;
  window.__vf_hooked = true;

  function full(url) {
    try {
      if (!url) return location.href;
      if (url.startsWith('//')) return location.protocol + url;
      if (url.startsWith('/')) return location.protocol + '//' + location.host + url;
      if (url.startsWith('blob:') || url.startsWith('data:')) return url;
      return new URL(url, location.href).href;
    } catch (e) { return url || ''; }
  }
  function base64(bytes) {
    var s = ''; for (var i = 0; i < bytes.length; i++) s += String.fromCharCode(bytes[i]);
    return btoa(s);
  }
  function mediaish(u) {
    return /\.(mp4|m3u8|webm|mov|mkv|ts)(\?|${'$'})/i.test(u) || /m3u8|\.mp4/i.test(u);
  }

  // ---- XHR ----
  try {
    var X = XMLHttpRequest.prototype;
    if (!X.__vf_open) {
      var _open = X.open, _send = X.send, _set = X.setRequestHeader;
      X.__vf_open = true;
      X.open = function (m, u) { this.__vf_m = m; this.__vf_u = u; this.__vf_h = {}; return _open.apply(this, arguments); };
      X.setRequestHeader = function (k, v) { try { this.__vf_h[k] = v; } catch (e) {} return _set.apply(this, arguments); };
      X.send = function (body) {
        try {
          var u = full(this.__vf_u || '');
          var b = '';
          if (typeof body === 'string') b = body;
          else if (body instanceof Uint8Array) b = 'base64@@@' + base64(body);
          if (this.__vf_m && this.__vf_m.toUpperCase() !== 'GET') {
            JHK.onRequest(u, this.__vf_m.toUpperCase(), b, JSON.stringify(this.__vf_h || {}));
          } else if (mediaish(u)) {
            JHK.onMedia(u, 'xhr');
          }
        } catch (e) {}
        return _send.apply(this, arguments);
      };
    }
  } catch (e) {}

  // ---- fetch ----
  try {
    if (!window.__vf_fetch) {
      window.__vf_fetch = window.fetch;
      window.fetch = function (input, init) {
        try {
          var u, m = 'GET', body = '', headers = {};
          if (typeof input === 'string') { u = full(input); }
          else if (input && input.url) { u = full(input.url); m = (input.method || 'GET').toUpperCase(); }
          if (init) {
            if (init.method) m = init.method.toUpperCase();
            if (init.body) body = (typeof init.body === 'string') ? init.body : '[binary]';
            if (init.headers) {
              if (typeof init.headers.forEach === 'function') init.headers.forEach(function (v, k) { headers[k] = v; });
              else headers = init.headers;
            }
          }
          if (u) {
            if (m !== 'GET') JHK.onRequest(u, m, body, JSON.stringify(headers));
            else if (mediaish(u)) JHK.onMedia(u, 'fetch');
          }
        } catch (e) {}
        return window.__vf_fetch.apply(this, arguments);
      };
    }
  } catch (e) {}

  // ---- forms ----
  try {
    var F = HTMLFormElement.prototype;
    if (!F.__vf_submit) {
      var _submit = F.submit;
      F.__vf_submit = true;
      F.submit = function () {
        try {
          if ((this.method || 'get').toLowerCase() !== 'get') {
            var pairs = [];
            for (var i = 0; i < this.elements.length; i++) {
              var el = this.elements[i];
              if (el.name) pairs.push(encodeURIComponent(el.name) + '=' + encodeURIComponent(el.value || ''));
            }
            JHK.onRequest(full(this.action || ''), (this.method || 'POST').toUpperCase(), pairs.join('&'), '{}');
          }
        } catch (e) {}
        return _submit.apply(this, arguments);
      };
    }
  } catch (e) {}

  // ---- DOM media scanner ----
  function scan() {
    try {
      var vids = document.getElementsByTagName('video');
      for (var i = 0; i < vids.length; i++) {
        var v = vids[i];
        var src = v.currentSrc || v.src || '';
        if (src && src.indexOf('blob:') !== 0) JHK.onMedia(full(src), 'video');
        var sources = v.getElementsByTagName('source');
        for (var j = 0; j < sources.length; j++) {
          if (sources[j].src) JHK.onMedia(full(sources[j].src), 'source');
        }
      }
      var links = document.querySelectorAll('a[href]');
      for (var k = 0; k < links.length && k < 300; k++) {
        var h = links[k].href;
        if (h && mediaish(h)) JHK.onMedia(full(h), 'link');
      }
      // inline JSON in scripts containing escaped media URLs
      var scripts = document.getElementsByTagName('script');
      for (var s = 0; s < scripts.length; s++) {
        var txt = scripts[s].textContent || '';
        if (txt.length > 200000) continue;
        var re = /https?:(?:\\u002F|\\\/|\/){2}[^"'\s<>]+?\.(?:mp4|m3u8|webm)(?:[^"'\s<>]*)/gi;
        var m; var guard = 0;
        while ((m = re.exec(txt)) !== null && guard++ < 20) {
          JHK.onMedia(m[0].replace(/\\u002F/g, '/').replace(/\\\//g, '/'), 'inline');
        }
      }
    } catch (e) {}
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', scan);
  else scan();
  try {
    var obs = new MutationObserver(function () { scan(); });
    obs.observe(document.documentElement, { childList: true, subtree: true });
  } catch (e) {}
  setInterval(scan, 1500);
})();
""".trimIndent()
}
