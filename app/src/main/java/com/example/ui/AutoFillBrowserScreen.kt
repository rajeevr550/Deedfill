package com.example.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.print.PrintAttributes
import android.print.PrintManager
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.FilterCenterFocus
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.auth.findActivity
import com.example.data.AutoFillResult
import com.example.data.AutoFillScriptBuilder
import com.example.data.DeedFieldCatalog
import com.example.data.DeedRepository
import com.example.data.DemoPortalHtml
import com.example.data.PortalPresets
import com.example.data.PortalTemplate
import com.example.data.RegisteredDeed
import com.example.data.TextFormatHelper
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer
import org.json.JSONObject
import kotlin.math.roundToInt

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

// Unlocks full zoom out & in with wide desktop viewport (1360px) so Bihar Bhumi forms and modals fit completely on phone screens
private const val UNLOCK_ZOOM_JS_DESKTOP = """
(function() {
  try {
    var meta = document.querySelector('meta[name="viewport"]');
    if (!meta) {
      meta = document.createElement('meta');
      meta.name = 'viewport';
      document.head.appendChild(meta);
    }
    meta.setAttribute('content', 'width=1360, minimum-scale=0.1, maximum-scale=5.0, user-scalable=yes');
  } catch (e) {}
})();
"""

private const val UNLOCK_ZOOM_JS_MOBILE = """
(function() {
  try {
    var meta = document.querySelector('meta[name="viewport"]');
    if (!meta) {
      meta = document.createElement('meta');
      meta.name = 'viewport';
      document.head.appendChild(meta);
    }
    meta.setAttribute('content', 'width=device-width, initial-scale=0.85, minimum-scale=0.25, maximum-scale=5.0, user-scalable=yes');
  } catch (e) {}
})();
"""

private fun buildCssZoomJs(percent: Int): String = """
(function() {
  try {
    var z = ${percent / 100.0};
    document.documentElement.style.zoom = String(z);
    if (document.body) {
      document.body.style.transformOrigin = '0 0';
    }
  } catch (e) {}
})();
"""

// Safe, non-mutating, closed-loop popup fitter:
// - NEVER re-parents DOM nodes (keeps ASP.NET postbacks & ModalPopupExtender 100% intact)
// - NEVER runs a MutationObserver
// - NEVER modifies html/body overflow
// - Detects Bihar Bhumi popups BOTH by Hindi/English text (both ब/व spellings, no length cap)
//   AND by geometry (any visible overlay/modal or large box clipped off the left edge)
// - Resets negative left / margin-left / transform on both the modal root and inner wrappers
// - Re-measures getBoundingClientRect() after clamping to compensate for CSS zoom offsets
private const val SAFE_FIT_VISIBLE_MODAL_JS = """
(function() {
  try {
    var details = [];
    var fixedCount = 0;
    var frameCount = 0;
    var seen = [];

    function markSeen(el) {
      if (seen.indexOf(el) !== -1) return false;
      seen.push(el);
      return true;
    }

    function isVisible(el, win) {
      if (!el || !el.getBoundingClientRect) return false;
      var cs = (win || window).getComputedStyle(el);
      if (cs.display === 'none' || cs.visibility === 'hidden' || parseFloat(cs.opacity || '1') <= 0.02) return false;
      var r = el.getBoundingClientRect();
      return r.width >= 80 && r.height >= 14;
    }

    function describeEl(el, rBefore, rAfter, csPos) {
      var tag = (el.tagName || '').toLowerCase();
      var id = el.id ? ('#' + el.id) : '';
      var cls = (typeof el.className === 'string' && el.className.trim())
        ? ('.' + el.className.trim().split(/\s+/).slice(0, 2).join('.'))
        : '';
      return tag + id + cls + '[' + csPos + ' ' + Math.round(rBefore.left) + '->' + Math.round(rAfter.left) + ' w:' + Math.round(rAfter.width) + ']';
    }

    function hasModalText(txt) {
      if (!txt) return false;
      return txt.indexOf('बिक्रेता') !== -1 ||
        txt.indexOf('विक्रेता') !== -1 ||
        txt.indexOf('जमाबंदीदार') !== -1 ||
        txt.indexOf('Transacted Area') !== -1 ||
        txt.indexOf('चौहद्दी') !== -1 ||
        (txt.indexOf('खाता') !== -1 && (txt.indexOf('खेसरा') !== -1 || txt.indexOf('प्लाट') !== -1));
    }

    function isBackdropOnly(el, cs) {
      if (!el) return true;
      var hasContent = el.querySelector && el.querySelector('table, input, select, button, textarea');
      if (!hasContent) {
        var t = (el.textContent || '').trim();
        if (t.length < 10) return true;
      }
      var cls = (typeof el.className === 'string') ? el.className.toLowerCase() : '';
      if (cls.indexOf('backdrop') !== -1 || cls.indexOf('modal-background') !== -1 || cls.indexOf('overlay') !== -1) {
        if (!hasContent) return true;
      }
      return false;
    }

    function applyClamp(el, win) {
      var cs = win.getComputedStyle(el);
      var rBefore = el.getBoundingClientRect();
      var vw = win.innerWidth || (win.document.documentElement ? win.document.documentElement.clientWidth : 1000);
      var vh = win.innerHeight || 700;
      var csPos = cs.position;
      var zRaw = win.document.documentElement ? parseFloat(win.document.documentElement.style.zoom || '1') : 1;
      var z = (isFinite(zRaw) && zRaw > 0.1) ? zRaw : 1;

      var isPositioned = (csPos === 'fixed' || csPos === 'absolute' || csPos === 'relative' || csPos === 'sticky');
      var negLeft = parseFloat(cs.left || '0') < -2 || parseFloat(cs.marginLeft || '0') < -6 || rBefore.left < -2;
      var hasTransform = cs.transform && cs.transform !== 'none';
      var overflowsRight = rBefore.right > vw + 4;

      if (!isPositioned && !negLeft && !hasTransform && !overflowsRight) {
        if (cs.overflowX === 'hidden' && rBefore.width >= 260) {
          el.style.setProperty('overflow-x', 'auto', 'important');
          el.style.setProperty('-webkit-overflow-scrolling', 'touch', 'important');
        }
        return false;
      }

      if (csPos === 'fixed' || csPos === 'absolute') {
        el.style.setProperty('left', '6px', 'important');
        el.style.setProperty('right', '6px', 'important');
        el.style.setProperty('width', 'auto', 'important');
        el.style.setProperty('min-width', '0px', 'important');
        el.style.setProperty('max-width', 'none', 'important');
        el.style.setProperty('margin-left', '0px', 'important');
        el.style.setProperty('margin-right', '0px', 'important');
        el.style.setProperty('transform', 'none', 'important');
        el.style.setProperty('box-sizing', 'border-box', 'important');
        el.style.setProperty('overflow-x', 'auto', 'important');
        el.style.setProperty('overflow-y', 'auto', 'important');
        el.style.setProperty('-webkit-overflow-scrolling', 'touch', 'important');
        if (rBefore.top < 6 || parseFloat(cs.top || '0') < 0) {
          el.style.setProperty('top', '12px', 'important');
          el.style.setProperty('margin-top', '0px', 'important');
        }
        if (rBefore.height > vh * 0.92) {
          el.style.setProperty('max-height', Math.round(vh * 0.9 / z) + 'px', 'important');
        }
      } else {
        // Static or relative element shifted left or overflowing right
        el.style.setProperty('left', '0px', 'important');
        el.style.setProperty('right', 'auto', 'important');
        el.style.setProperty('margin-left', '0px', 'important');
        el.style.setProperty('margin-right', '0px', 'important');
        el.style.setProperty('transform', 'none', 'important');
        if (el.tagName !== 'TABLE') {
          el.style.setProperty('max-width', '100%', 'important');
          el.style.setProperty('box-sizing', 'border-box', 'important');
          if (rBefore.width > vw - 12 || overflowsRight || negLeft) {
            el.style.setProperty('overflow-x', 'auto', 'important');
            el.style.setProperty('-webkit-overflow-scrolling', 'touch', 'important');
          }
        }
      }

      // Closed-loop check: if CSS zoom or an un-clamped ancestor STILL leaves it clipped left, compensate with exact measured delta
      var rAfter = el.getBoundingClientRect();
      if (rAfter.left < -1) {
        var curLeft = parseFloat(win.getComputedStyle(el).left || '0');
        if (!isFinite(curLeft)) curLeft = 0;
        var fixPx = Math.round(curLeft + (-rAfter.left + 8) / z);
        if (csPos !== 'fixed' && csPos !== 'absolute') {
          el.style.setProperty('position', 'relative', 'important');
        }
        el.style.setProperty('left', fixPx + 'px', 'important');
        el.style.setProperty('right', 'auto', 'important');
        if (el.tagName !== 'TABLE') {
          el.style.setProperty('width', Math.max(300, Math.round((vw - 16) / z)) + 'px', 'important');
          el.style.setProperty('overflow-x', 'auto', 'important');
        }
        rAfter = el.getBoundingClientRect();
      } else if (csPos === 'fixed' && rAfter.right > vw + 4) {
        el.style.setProperty('width', Math.max(300, Math.round((vw - 16) / z)) + 'px', 'important');
        el.style.setProperty('right', 'auto', 'important');
        rAfter = el.getBoundingClientRect();
      }

      if (Math.abs(rAfter.left - rBefore.left) > 2 || Math.abs(rAfter.width - rBefore.width) > 4 || negLeft || overflowsRight) {
        if (details.length < 4) {
          details.push(describeEl(el, rBefore, rAfter, csPos));
        }
        return true;
      }
      return false;
    }

    function fixDescendants(root, win) {
      if (!root || !root.querySelectorAll) return;
      var kids = root.querySelectorAll('div, section, form, table, fieldset');
      var vw = win.innerWidth || (win.document.documentElement ? win.document.documentElement.clientWidth : 1000);
      for (var k = 0; k < kids.length; k++) {
        var child = kids[k];
        if (!child || child.id === 'deedfill-toast' || !isVisible(child, win)) continue;
        var cs = win.getComputedStyle(child);
        var r = child.getBoundingClientRect();
        var tag = child.tagName;
        if (tag === 'TABLE') {
          // Keep multi-column data tables intact and scrollable inside their parent instead of crushing columns
          var txt = child.textContent || '';
          if (hasModalText(txt)) {
            child.style.setProperty('max-width', 'none', 'important');
            var parent = child.parentElement;
            if (parent && parent !== win.document.body) {
              parent.style.setProperty('overflow-x', 'auto', 'important');
              parent.style.setProperty('-webkit-overflow-scrolling', 'touch', 'important');
              parent.style.setProperty('max-width', '100%', 'important');
              parent.style.setProperty('box-sizing', 'border-box', 'important');
            }
          }
          continue;
        }
        var childNeg = parseFloat(cs.left || '0') < -2 || parseFloat(cs.marginLeft || '0') < -6 || r.left < -2;
        var childTransform = cs.transform && cs.transform !== 'none';
        if (childNeg || childTransform || (r.width > vw && cs.overflowX === 'hidden')) {
          if (markSeen(child) && applyClamp(child, win)) {
            fixedCount++;
          }
        } else if (cs.overflowX === 'hidden' && r.width >= 260) {
          child.style.setProperty('overflow-x', 'auto', 'important');
        }
      }
    }

    function walkAncestorsAndFix(startEl, win) {
      var cur = startEl;
      var curWin = win || window;
      var steps = 0;
      var highestModal = null;
      while (cur && steps < 30) {
        var doc = curWin.document;
        if (cur === doc.body || cur === doc.documentElement) {
          try {
            if (curWin !== curWin.parent && curWin.frameElement) {
              curWin = curWin.parent;
              cur = curWin.frameElement;
              if (markSeen(cur) && applyClamp(cur, curWin)) fixedCount++;
              cur = cur.parentElement;
              steps++;
              continue;
            }
          } catch (e) {}
          break;
        }
        if (isVisible(cur, curWin)) {
          var cs = curWin.getComputedStyle(cur);
          var r = cur.getBoundingClientRect();
          if (cs.position === 'fixed' || cs.position === 'absolute') {
            highestModal = cur;
          }
          var negLeft = parseFloat(cs.left || '0') < -2 || parseFloat(cs.marginLeft || '0') < -6 || r.left < -2;
          var hasTransform = cs.transform && cs.transform !== 'none';
          if (cs.position === 'fixed' || cs.position === 'absolute' || negLeft || (hasTransform && r.width > 260)) {
            if (markSeen(cur) && applyClamp(cur, curWin)) {
              fixedCount++;
            }
          } else if (cs.overflowX === 'hidden' && r.width > 240) {
            cur.style.setProperty('overflow-x', 'auto', 'important');
            cur.style.setProperty('-webkit-overflow-scrolling', 'touch', 'important');
          }
        }
        cur = cur.parentElement;
        steps++;
      }
      if (highestModal) {
        fixDescendants(highestModal, curWin);
      }
    }

    function scanWin(win) {
      try {
        var doc = win.document;
        if (!doc) return;
        var vw = win.innerWidth || (doc.documentElement ? doc.documentElement.clientWidth : 1000);

        // Pass 1: Pure geometric scan — find ANY visible floating modal or large box clipped off the left edge
        var blocks = doc.querySelectorAll('div, section, form, table, iframe, fieldset');
        for (var i = 0; i < blocks.length; i++) {
          var el = blocks[i];
          if (!el || el === doc.body || el === doc.documentElement || el.id === 'deedfill-toast') continue;
          if (!isVisible(el, win)) continue;
          var cs = win.getComputedStyle(el);
          var r = el.getBoundingClientRect();
          if (r.width < 260 || r.height < 110) continue;
          if (isBackdropOnly(el, cs)) continue;

          var isFloating = (cs.position === 'fixed' || cs.position === 'absolute') && (parseInt(cs.zIndex || '0', 10) > 0 || el.querySelector('table'));
          var isClippedLeft = r.left < -4 || parseFloat(cs.marginLeft || '0') < -8 || parseFloat(cs.left || '0') < -4;
          var isOverWide = (cs.position === 'fixed' || cs.position === 'absolute') && r.width > vw * 0.65 && (r.right > vw + 4 || r.left < 0);

          if (isFloating || isClippedLeft || isOverWide) {
            if (markSeen(el) && applyClamp(el, win)) {
              fixedCount++;
            }
            if (isFloating || isOverWide) {
              fixDescendants(el, win);
            }
            if (isClippedLeft && el.parentElement) {
              walkAncestorsAndFix(el.parentElement, win);
            }
          }
        }

        // Pass 2: Semantic Bihar Bhumi popup scan (no length limit, supports both ब/व spellings)
        var textNodes = doc.querySelectorAll('table, div, h1, h2, h3, h4, span');
        for (var j = 0; j < textNodes.length; j++) {
          var tel = textNodes[j];
          if (!tel || tel.id === 'deedfill-toast' || !isVisible(tel, win)) continue;
          var tag = tel.tagName;
          var txt = tel.textContent || '';
          var isPopupTable = (tag === 'TABLE') && hasModalText(txt);
          var isPopupTitle = (tag !== 'TABLE') && txt.length < 300 &&
            (txt.indexOf('बिक्रेता के जमाबंदीदार') !== -1 || txt.indexOf('विक्रेता के जमाबंदीदार') !== -1 || txt.indexOf('जमाबंदीदार का विवरण') !== -1);
          if (isPopupTable || isPopupTitle) {
            if (isPopupTable) {
              tel.style.setProperty('max-width', 'none', 'important');
              if (tel.parentElement && tel.parentElement !== doc.body) {
                tel.parentElement.style.setProperty('overflow-x', 'auto', 'important');
                tel.parentElement.style.setProperty('-webkit-overflow-scrolling', 'touch', 'important');
              }
            }
            walkAncestorsAndFix(tel.parentElement || tel, win);
          }
        }

        var frames = doc.querySelectorAll('iframe, frame');
        frameCount += frames.length;
        for (var f = 0; f < frames.length; f++) {
          try {
            if (frames[f].contentWindow) scanWin(frames[f].contentWindow);
          } catch (e) {}
        }
      } catch (e) {}
    }

    scanWin(window);

    var zoomVal = document.documentElement ? (document.documentElement.style.zoom || '1') : '1';
    var vwTop = window.innerWidth || (document.documentElement ? document.documentElement.clientWidth : 0);
    return JSON.stringify({
      fixed: fixedCount,
      info: details.length ? details.join(' | ') : ('z:' + zoomVal + ' vw:' + vwTop + ' f:' + frameCount),
      vw: vwTop,
      zoom: zoomVal,
      frames: frameCount
    });
  } catch (e) {
    return JSON.stringify({ fixed: 0, info: 'err:' + String(e), vw: 0, zoom: '?', frames: 0 });
  }
})();
"""

// Passive, non-blocking listener: NEVER prevents click, NEVER mutates DOM during ASP.NET postback,
// only schedules SAFE_FIT_VISIBLE_MODAL_JS shortly after a user tap so newly opened popups center smoothly.
private const val PASSIVE_POPUP_AUTO_FIT_JS = """
(function() {
  try {
    if (window.__deedfillPopupAutoFitInstalled) return;
    window.__deedfillPopupAutoFitInstalled = true;
    var runFit = function() {
      $SAFE_FIT_VISIBLE_MODAL_JS
    };
    document.addEventListener('click', function(ev) {
      try {
        var t = ev.target;
        var label = '';
        for (var i = 0; i < 3 && t; i++) {
          label += ' ' + (t.innerText || t.value || t.title || '');
          t = t.parentElement;
        }
        var lower = label.toLowerCase();
        var likelyPopupBtn = lower.indexOf('plot') !== -1 ||
          lower.indexOf('add') !== -1 ||
          lower.indexOf('click here') !== -1 ||
          lower.indexOf('jamabandi') !== -1 ||
          label.indexOf('जमाबंदी') !== -1 ||
          label.indexOf('प्लाट') !== -1 ||
          label.indexOf('खेसरा') !== -1;
        setTimeout(runFit, 650);
        setTimeout(runFit, 1400);
        if (likelyPopupBtn) {
          setTimeout(runFit, 2400);
        }
      } catch (e) {}
    }, false);
  } catch (e) {}
})();
"""

private fun showPopupFitToast(context: Context, rawResult: String?) {
    try {
        val cleaned = rawResult?.trim().orEmpty()
        val jsonStr = if (cleaned.startsWith("\"") && cleaned.endsWith("\"")) {
            JSONObject("{\"v\":$cleaned}").getString("v")
        } else {
            cleaned
        }
        val obj = JSONObject(jsonStr)
        val fixed = obj.optInt("fixed", 0)
        val info = obj.optString("info", "")
        val msg = if (fixed > 0) {
            "Popup fit ($fixed): $info"
        } else {
            "No clipped popup ($info)"
        }
        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
    } catch (_: Exception) {
        Toast.makeText(context, "Popup fit checked", Toast.LENGTH_SHORT).show()
    }
}

/**
 * Holds a single live WebView across tab switches, editor navigation, and app backgrounding
 * so filled Bihar Bhumi form fields, login cookies, scroll offset, and zoom are never lost.
 */
class PersistentBrowserState(
    context: Context,
    initialUrl: String
) {
    var loadedRootUrl: String = ""
    var currentUrl: String = initialUrl
    var isLoading: Boolean = false
    var desktopMode: Boolean = true
    var zoomPercent: Int = 70
    var onPageStateChanged: (() -> Unit)? = null
    var onShowFileChooserRequest: ((Intent) -> Unit)? = null
    private var pendingFileCallback: ValueCallback<Array<Uri>>? = null

    fun completeFileChooser(uris: Array<Uri>?) {
        pendingFileCallback?.onReceiveValue(uris)
        pendingFileCallback = null
    }

    private fun resolveMimeTypes(rawTypes: Array<String>?): List<String> {
        if (rawTypes.isNullOrEmpty()) return emptyList()
        val mimeMap = MimeTypeMap.getSingleton()
        val resolved = linkedSetOf<String>()
        for (raw in rawTypes) {
            for (token in raw.split(",")) {
                val t = token.trim().lowercase()
                if (t.isEmpty() || t == "*/*") continue
                if (t.contains("/")) {
                    resolved.add(t)
                } else {
                    val ext = t.removePrefix(".")
                    val mapped = mimeMap.getMimeTypeFromExtension(ext)
                    if (!mapped.isNullOrBlank()) resolved.add(mapped)
                }
            }
        }
        return resolved.toList()
    }

    // CRITICAL: Must use Activity context (not applicationContext) so <select> dropdown popups and dialogs can open!
    @SuppressLint("SetJavaScriptEnabled")
    val webView: WebView = WebView(context.findActivity() ?: context).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.javaScriptCanOpenWindowsAutomatically = true
        settings.setSupportMultipleWindows(false)
        settings.allowFileAccess = false
        // Required so WebView can read content:// URIs picked via Android's document chooser (<input type="file">)
        settings.allowContentAccess = true
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        settings.setSupportZoom(true)
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.textZoom = 100
        settings.userAgentString = DESKTOP_USER_AGENT
        setInitialScale(0)
        isHorizontalScrollBarEnabled = true
        isVerticalScrollBarEnabled = true
        webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                // Cancel any previous pending callback so <input type="file"> never freezes
                pendingFileCallback?.onReceiveValue(null)
                pendingFileCallback = filePathCallback

                val allowMultiple = fileChooserParams?.mode == FileChooserParams.MODE_OPEN_MULTIPLE
                val mimeTypes = resolveMimeTypes(fileChooserParams?.acceptTypes)

                val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = if (mimeTypes.size == 1) mimeTypes[0] else "*/*"
                    if (mimeTypes.size > 1) {
                        putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes.toTypedArray())
                    }
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, allowMultiple)
                }

                val launcher = onShowFileChooserRequest
                if (launcher != null) {
                    launcher(intent)
                    return true
                }

                pendingFileCallback?.onReceiveValue(null)
                pendingFileCallback = null
                return false
            }
        }

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)

        // Hook window.print() so Bihar Bhumi's own Print receipt button opens Android Print / Save-as-PDF
        addJavascriptInterface(object {
            @JavascriptInterface
            fun printPage() {
                post {
                    val act = this@apply.context.findActivity() ?: this@apply.context
                    printCurrentPage(act)
                }
            }
        }, "DeedFillPrint")

        // Support receipt / acknowledgement PDF downloads directly to Downloads folder
        setDownloadListener { downloadUrl, userAgent, contentDisposition, mimetype, _ ->
            try {
                if (downloadUrl.startsWith("http://") || downloadUrl.startsWith("https://")) {
                    val fileName = URLUtil.guessFileName(downloadUrl, contentDisposition, mimetype)
                        .ifBlank { "DeedFill_Receipt_${System.currentTimeMillis()}.pdf" }
                    val request = DownloadManager.Request(Uri.parse(downloadUrl)).apply {
                        setMimeType(mimetype)
                        addRequestHeader("User-Agent", userAgent)
                        val cookies = CookieManager.getInstance().getCookie(downloadUrl)
                        if (!cookies.isNullOrBlank()) addRequestHeader("Cookie", cookies)
                        setTitle(fileName)
                        setDescription("Downloading from Bihar Bhumi via DeedFill")
                        setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                    }
                    val dm = this@apply.context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                    dm.enqueue(request)
                    Toast.makeText(this@apply.context, "Downloading $fileName...", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this@apply.context, "Tap Print / PDF to save this receipt as PDF", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@apply.context, "Download failed — tap Print / PDF to save", Toast.LENGTH_LONG).show()
            }
        }

        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val scheme = request?.url?.scheme?.lowercase() ?: return true
                return !(scheme == "http" || scheme == "https")
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                isLoading = true
                if (!url.isNullOrBlank() && url != "about:blank") {
                    currentUrl = url
                }
                onPageStateChanged?.invoke()
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                isLoading = false
                if (!url.isNullOrBlank() && url != "about:blank") {
                    currentUrl = url
                }
                // Apply wide desktop viewport (1360px) so the full Bihar Bhumi form and modals fit horizontally
                val vpJs = if (desktopMode) UNLOCK_ZOOM_JS_DESKTOP else UNLOCK_ZOOM_JS_MOBILE
                view?.evaluateJavascript(vpJs, null)
                view?.evaluateJavascript(buildCssZoomJs(zoomPercent), null)
                view?.evaluateJavascript(PASSIVE_POPUP_AUTO_FIT_JS, null)
                view?.evaluateJavascript(
                    "(function(){try{if(!window.__dfPrintHooked){window.__dfPrintHooked=true;window.print=function(){if(window.DeedFillPrint&&window.DeedFillPrint.printPage){window.DeedFillPrint.printPage();}};}}catch(e){}})();",
                    null
                )
                // Fit overview width automatically for Desktop mode
                if (desktopMode) {
                    var tries = 0
                    while (view?.canZoomOut() == true && tries < 10) {
                        view.zoomOut()
                        tries++
                    }
                }
                onPageStateChanged?.invoke()
            }

            override fun onScaleChanged(view: WebView?, oldScale: Float, newScale: Float) {
                // Keep zoom badge synced to user's explicit zoom control percent
                onPageStateChanged?.invoke()
            }
        }
    }

    fun applyDesktopMode(enabled: Boolean, reloadNow: Boolean) {
        desktopMode = enabled
        webView.settings.userAgentString = if (enabled) DESKTOP_USER_AGENT else null
        webView.settings.useWideViewPort = true
        webView.settings.loadWithOverviewMode = true
        if (reloadNow) {
            webView.reload()
        }
    }

    fun loadIfNeeded(targetUrl: String, forceReload: Boolean = false) {
        val normalizedTarget = targetUrl.trim()
        if (normalizedTarget.isBlank()) return
        // Do NOT reload if this exact portal root is already open (preserves filled form state!)
        if (!forceReload && loadedRootUrl.isNotBlank() && isSamePortalTarget(loadedRootUrl, normalizedTarget)) {
            return
        }
        loadedRootUrl = normalizedTarget
        currentUrl = normalizedTarget
        if (normalizedTarget == PortalPresets.DEMO_URL) {
            webView.loadDataWithBaseURL(
                PortalPresets.DEMO_URL,
                DemoPortalHtml.content,
                "text/html",
                "UTF-8",
                null
            )
        } else if (DeedRepository.normalizeHttpUrl(normalizedTarget) != null) {
            webView.loadUrl(normalizedTarget)
        }
        onPageStateChanged?.invoke()
    }

    private fun isSamePortalTarget(existingRoot: String, nextTarget: String): Boolean {
        if (existingRoot == nextTarget) return true
        val existingDomain = DeedRepository.extractDomain(existingRoot)
        val nextDomain = DeedRepository.extractDomain(nextTarget)
        // If user is already inside Bihar Bhumi (e.g. MutationForm.aspx), never reload back to home
        return existingDomain.isNotBlank() && existingDomain == nextDomain && existingRoot != PortalPresets.DEMO_URL && nextTarget != PortalPresets.DEMO_URL
    }

    fun zoomIn() {
        zoomPercent = (zoomPercent + 15).coerceAtMost(250)
        webView.evaluateJavascript(buildCssZoomJs(zoomPercent), null)
        webView.zoomIn()
        onPageStateChanged?.invoke()
    }

    fun zoomOut() {
        zoomPercent = (zoomPercent - 15).coerceAtLeast(30)
        webView.evaluateJavascript(buildCssZoomJs(zoomPercent), null)
        var tries = 0
        while (webView.canZoomOut() && tries < 2) {
            webView.zoomOut()
            tries++
        }
        onPageStateChanged?.invoke()
    }

    fun resetZoom() {
        zoomPercent = if (desktopMode) 70 else 100
        webView.settings.textZoom = 100
        val vpJs = if (desktopMode) UNLOCK_ZOOM_JS_DESKTOP else UNLOCK_ZOOM_JS_MOBILE
        webView.evaluateJavascript(vpJs, null)
        webView.evaluateJavascript(buildCssZoomJs(zoomPercent), null)
        webView.postDelayed({
            webView.evaluateJavascript(SAFE_FIT_VISIBLE_MODAL_JS, null)
        }, 120L)
        var attempts = 0
        while (webView.canZoomOut() && attempts < 10) {
            webView.zoomOut()
            attempts++
        }
        onPageStateChanged?.invoke()
    }

    fun fitVisiblePopup(onResult: (String?) -> Unit) {
        webView.evaluateJavascript(SAFE_FIT_VISIBLE_MODAL_JS) { raw ->
            onResult(raw)
        }
    }

    fun printCurrentPage(hostContext: Context) {
        try {
            val activity = hostContext.findActivity() ?: hostContext
            val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            if (printManager == null) {
                Toast.makeText(hostContext, "Print service unavailable on this device", Toast.LENGTH_SHORT).show()
                return
            }
            val jobName = "DeedFill_Receipt_${System.currentTimeMillis()}"
            val adapter = webView.createPrintDocumentAdapter(jobName)
            printManager.print(jobName, adapter, PrintAttributes.Builder().build())
        } catch (e: Exception) {
            Toast.makeText(hostContext, "Could not open Print / Save PDF dialog", Toast.LENGTH_SHORT).show()
        }
    }

    fun destroy() {
        onPageStateChanged = null
        onShowFileChooserRequest = null
        completeFileChooser(null)
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.stopLoading()
        webView.destroy()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoFillBrowserScreen(
    browserState: PersistentBrowserState,
    deeds: List<RegisteredDeed>,
    selectedDeed: RegisteredDeed?,
    targetUrl: String,
    templates: List<PortalTemplate>,
    lastResult: AutoFillResult?,
    onSelectDeed: (RegisteredDeed) -> Unit,
    onNavigateUrl: (String) -> Boolean,
    onFillResult: (AutoFillResult) -> Unit,
    onDismissResult: () -> Unit,
    onGoUploadDeed: () -> Unit
) {
    val context = LocalContext.current
    var urlText by remember { mutableStateOf(browserState.currentUrl.ifBlank { targetUrl }) }
    var isPageLoading by remember { mutableStateOf(browserState.isLoading) }
    var desktopMode by remember { mutableStateOf(browserState.desktopMode) }
    var zoomPercent by remember { mutableIntStateOf(browserState.zoomPercent) }
    var onlyFillEmpty by remember { mutableStateOf(true) }
    var isExpandedView by remember { mutableStateOf(false) }
    var showDeedMenu by remember { mutableStateOf(false) }
    var showCopySheet by remember { mutableStateOf(false) }
    var showPdfToolsSheet by remember { mutableStateOf(false) }
    var verifyRows by remember { mutableStateOf<List<VerifyRow>?>(null) }

    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uris = if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            val clipData = data?.clipData
            when {
                clipData != null && clipData.itemCount > 0 -> {
                    Array(clipData.itemCount) { i -> clipData.getItemAt(i).uri }
                }
                data?.data != null -> arrayOf(data.data!!)
                else -> WebChromeClient.FileChooserParams.parseResult(result.resultCode, data)
            }
        } else {
            null
        }
        browserState.completeFileChooser(uris)
    }

    // Keep UI synced with live persistent WebView state & file chooser bridge
    LaunchedEffect(browserState) {
        browserState.onPageStateChanged = {
            isPageLoading = browserState.isLoading
            zoomPercent = browserState.zoomPercent
            if (browserState.currentUrl.isNotBlank() && browserState.currentUrl != "about:blank") {
                urlText = browserState.currentUrl
            }
        }
    }

    DisposableEffect(browserState) {
        browserState.onShowFileChooserRequest = { intent ->
            try {
                fileChooserLauncher.launch(Intent.createChooser(intent, "Choose Document"))
            } catch (_: ActivityNotFoundException) {
                browserState.completeFileChooser(null)
                Toast.makeText(context, "No file manager found to pick document", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                browserState.completeFileChooser(null)
                Toast.makeText(context, "Could not open file picker", Toast.LENGTH_SHORT).show()
            }
        }
        onDispose {
            browserState.onShowFileChooserRequest = null
        }
    }

    // Load only when the target portal genuinely changes — never wipes filled form fields on resume!
    LaunchedEffect(targetUrl) {
        browserState.loadIfNeeded(targetUrl, forceReload = false)
        urlText = browserState.currentUrl.ifBlank { targetUrl }
    }

    val effectiveDeed = selectedDeed ?: deeds.firstOrNull()
    val matchingTemplate = remember(urlText, targetUrl, templates) {
        val domain = DeedRepository.extractDomain(urlText.ifBlank { targetUrl })
        if (domain.isBlank()) null
        else templates.firstOrNull {
            val td = it.domain.lowercase().removePrefix("www.")
            td.isNotBlank() && (domain == td || domain.endsWith(".$td"))
        }
    }

    if (showCopySheet && effectiveDeed != null) {
        ModalBottomSheet(onDismissRequest = { showCopySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = "Quick-Copy Deed Fields",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Tap any value to copy for dropdowns or manual fields on Bihar Bhumi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                val populated = remember(effectiveDeed) {
                    val flat = DeedFieldCatalog.fields.mapNotNull { meta ->
                        val v = effectiveDeed.fieldValue(meta.key).trim()
                        if (v.isNotEmpty()) Triple(meta.key, meta.label, v) else null
                    }
                    val plotItems = effectiveDeed.parsedPlotRows().flatMapIndexed { idx, row ->
                        val prefix = if (row.khesraNumber.isNotBlank()) "Plot ${row.khesraNumber}" else "Plot #${idx + 1}"
                        listOfNotNull(
                            row.transactedAreaAcre.takeIf { it.isNotBlank() }?.let { Triple("plot_${idx}_acre", "$prefix • Acre (एकड़)", it) },
                            row.transactedAreaDecimal.takeIf { it.isNotBlank() }?.let { Triple("plot_${idx}_dec", "$prefix • Decimal (डिसमील)", it) },
                            row.boundaryNorth.takeIf { it.isNotBlank() }?.let { Triple("plot_${idx}_n", "$prefix • North (उत्तर)", it) },
                            row.boundarySouth.takeIf { it.isNotBlank() }?.let { Triple("plot_${idx}_s", "$prefix • South (दक्षिण)", it) },
                            row.boundaryEast.takeIf { it.isNotBlank() }?.let { Triple("plot_${idx}_e", "$prefix • East (पूर्व)", it) },
                            row.boundaryWest.takeIf { it.isNotBlank() }?.let { Triple("plot_${idx}_w", "$prefix • West (पश्चिम)", it) }
                        )
                    }
                    val extraBuyers = effectiveDeed.parsedBuyers().drop(1).flatMapIndexed { idx, p ->
                        val labelPrefix = "Buyer ${idx + 2}"
                        listOfNotNull(
                            p.name.takeIf { it.isNotBlank() }?.let { Triple("jbuyer_${idx}_name", "$labelPrefix • Name", it) },
                            p.fatherOrSpouse.takeIf { it.isNotBlank() }?.let { Triple("jbuyer_${idx}_father", "$labelPrefix • Father/Spouse", it) },
                            p.relation.takeIf { it.isNotBlank() }?.let { Triple("jbuyer_${idx}_rel", "$labelPrefix • Relation", it) },
                            p.pan.takeIf { it.isNotBlank() }?.let { Triple("jbuyer_${idx}_pan", "$labelPrefix • PAN", it) },
                            p.mobile.takeIf { it.isNotBlank() }?.let { Triple("jbuyer_${idx}_mob", "$labelPrefix • Mobile", it) },
                            p.address.takeIf { it.isNotBlank() }?.let { Triple("jbuyer_${idx}_addr", "$labelPrefix • Address", it) }
                        )
                    }
                    val extraSellers = effectiveDeed.parsedSellers().drop(1).flatMapIndexed { idx, p ->
                        val labelPrefix = "Seller ${idx + 2}"
                        listOfNotNull(
                            p.name.takeIf { it.isNotBlank() }?.let { Triple("jseller_${idx}_name", "$labelPrefix • Name", it) },
                            p.fatherOrSpouse.takeIf { it.isNotBlank() }?.let { Triple("jseller_${idx}_father", "$labelPrefix • Father/Spouse", it) },
                            p.relation.takeIf { it.isNotBlank() }?.let { Triple("jseller_${idx}_rel", "$labelPrefix • Relation", it) },
                            p.pan.takeIf { it.isNotBlank() }?.let { Triple("jseller_${idx}_pan", "$labelPrefix • PAN", it) },
                            p.address.takeIf { it.isNotBlank() }?.let { Triple("jseller_${idx}_addr", "$labelPrefix • Address", it) }
                        )
                    }
                    flat + extraSellers + extraBuyers + plotItems
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(populated, key = { it.first }) { (_, label, value) ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    copyToClipboard(context, label, value)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = value,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (TextFormatHelper.containsDevanagari(value)) {
                                    OutlinedButton(
                                        onClick = {
                                            val en = TextFormatHelper.transliterateToEnglish(value)
                                            copyToClipboard(context, "$label (EN)", en)
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .padding(end = 6.dp)
                                            .height(34.dp)
                                    ) {
                                        Text("EN", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "Copy $label",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPdfToolsSheet) {
        PdfToolsSheet(onDismiss = { showPdfToolsSheet = false })
    }

    val activeVerifyRows = verifyRows
    if (activeVerifyRows != null && effectiveDeed != null) {
        VerifyChecklistSheet(
            deed = effectiveDeed,
            rows = activeVerifyRows,
            onDismiss = { verifyRows = null }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Collapsible Browser Toolbar for maximum viewing room when filling wide forms
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnimatedVisibility(visible = !isExpandedView) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        // Active Deed selector + Desktop mode
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .clickable {
                                            if (deeds.isNotEmpty()) showDeedMenu = true
                                            else onGoUploadDeed()
                                        }
                                        .testTag("select_deed_dropdown")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Description,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = effectiveDeed?.title?.ifBlank { effectiveDeed.parsedType.label }
                                                ?: "Upload a deed first",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = Icons.Filled.ArrowDropDown,
                                            contentDescription = "Choose deed",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = showDeedMenu,
                                    onDismissRequest = { showDeedMenu = false }
                                ) {
                                    deeds.forEach { deed ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = deed.title.ifBlank { deed.parsedType.label },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            onClick = {
                                                showDeedMenu = false
                                                onSelectDeed(deed)
                                            }
                                        )
                                    }
                                }
                            }

                            FilterChip(
                                selected = desktopMode,
                                onClick = {
                                    desktopMode = !desktopMode
                                    browserState.applyDesktopMode(desktopMode, reloadNow = true)
                                },
                                label = { Text("Desktop", maxLines = 1) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.DesktopWindows,
                                        contentDescription = "Toggle desktop site mode",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }

                        // URL bar + in-site nav controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    if (browserState.webView.canGoBack()) {
                                        browserState.webView.goBack()
                                    }
                                }
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous page in website")
                            }
                            OutlinedTextField(
                                value = urlText,
                                onValueChange = { urlText = it },
                                placeholder = { Text("Enter website URL...") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                keyboardActions = KeyboardActions(onGo = {
                                    onNavigateUrl(urlText)
                                    browserState.loadIfNeeded(urlText, forceReload = true)
                                }),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("browser_url_input")
                            )
                            IconButton(onClick = {
                                if (urlText != browserState.currentUrl) {
                                    onNavigateUrl(urlText)
                                    browserState.loadIfNeeded(urlText, forceReload = true)
                                } else {
                                    browserState.webView.reload()
                                }
                            }) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Load or reload page")
                            }
                            IconButton(
                                onClick = {
                                    if (browserState.webView.canGoForward()) {
                                        browserState.webView.goForward()
                                    }
                                }
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next page in website")
                            }
                        }

                        // Portal Presets Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PortalPresets.items.forEach { preset ->
                                val selected = targetUrl == preset.url
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        urlText = preset.url
                                        onNavigateUrl(preset.url)
                                        browserState.loadIfNeeded(preset.url, forceReload = false)
                                    },
                                    label = { Text(preset.name, maxLines = 1) }
                                )
                            }
                        }

                        // Compact Tools Row: Verify Checklist, PDF Merge/Compress, Receipt Print/Save PDF
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val deed = effectiveDeed
                                    if (deed == null) {
                                        onGoUploadDeed()
                                    } else {
                                        browserState.webView.evaluateJavascript(READ_PORTAL_SNAPSHOT_JS) { raw ->
                                            verifyRows = buildVerifyRows(deed, raw)
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(36.dp)
                                    .testTag("browser_verify_button")
                            ) {
                                Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Verify", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = { showPdfToolsSheet = true },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(36.dp)
                                    .testTag("browser_pdf_tool_button")
                            ) {
                                Icon(Icons.Filled.Compress, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("PDF Tool", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = { browserState.printCurrentPage(context) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(36.dp)
                                    .testTag("browser_print_button")
                            ) {
                                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Print / PDF", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }

                // Compact Zoom + Full-Screen Strip (ALWAYS visible for fast Zoom In / Out & Reset!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = { browserState.zoomOut() },
                            modifier = Modifier.testTag("browser_zoom_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ZoomOut,
                                contentDescription = "Zoom out website"
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(36.dp)
                                .clickable { browserState.resetZoom() }
                                .testTag("browser_zoom_reset_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) {
                                Text(
                                    text = "${zoomPercent}%",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        IconButton(
                            onClick = { browserState.zoomIn() },
                            modifier = Modifier.testTag("browser_zoom_in_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ZoomIn,
                                contentDescription = "Zoom in website"
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                browserState.fitVisiblePopup { raw ->
                                    showPopupFitToast(context, raw)
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(40.dp)
                                .testTag("browser_fit_popup_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FilterCenterFocus,
                                contentDescription = "Center and fit visible popup",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Fit Popup",
                                maxLines = 1,
                                softWrap = false,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        if (isExpandedView) {
                            IconButton(
                                onClick = { browserState.webView.reload() }
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Reload page")
                            }
                        }
                        OutlinedButton(
                            onClick = { isExpandedView = !isExpandedView },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(40.dp)
                                .testTag("browser_expand_toggle")
                        ) {
                            Icon(
                                imageVector = if (isExpandedView) Icons.Filled.CloseFullscreen else Icons.Filled.OpenInFull,
                                contentDescription = if (isExpandedView) "Show toolbar" else "Full screen website view",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isExpandedView) "Bar" else "Full",
                                maxLines = 1,
                                softWrap = false,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        if (isPageLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        // Auto-Fill Result Banner (high-contrast text + explicit Hide button)
        AnimatedVisibility(visible = lastResult != null) {
            val res = lastResult
            if (res != null) {
                val isSuccess = res.error == null && res.filledCount > 0
                val bannerBg = if (isSuccess) EmeraldSuccessContainer else MaterialTheme.colorScheme.secondaryContainer
                val bannerFg = if (isSuccess) EmeraldSuccess else MaterialTheme.colorScheme.onSecondaryContainer
                Surface(
                    color = bannerBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = bannerFg,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = res.error ?: if (res.filledCount > 0) {
                                    "Filled ${res.filledCount} field(s) on this tab"
                                } else {
                                    "No matching empty fields found — use Copy or a mapping"
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = bannerFg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (res.matchedLabels.isNotEmpty()) {
                                Text(
                                    text = res.matchedLabels.joinToString(", "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = bannerFg.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onDismissResult,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, bannerFg.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(36.dp)
                                .testTag("dismiss_autofill_banner_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Hide filled fields banner",
                                tint = bannerFg,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Hide",
                                color = bannerFg,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // Reattached Persistent WebView Viewport (never recreated on tab switches or Back!)
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("autofill_webview"),
            factory = {
                val wv = browserState.webView
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv
            }
        )

        // Sticky Auto-Fill Control Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            shadowElevation = 6.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = onlyFillEmpty,
                    onClick = { onlyFillEmpty = !onlyFillEmpty },
                    label = { Text("Only Empty", maxLines = 1, softWrap = false) }
                )
                OutlinedButton(
                    onClick = { showCopySheet = true },
                    enabled = effectiveDeed != null,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("copy_fields_sheet_button")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy", maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = {
                        val deed = effectiveDeed
                        if (deed == null) {
                            onGoUploadDeed()
                        } else {
                            browserState.webView.evaluateJavascript(SAFE_FIT_VISIBLE_MODAL_JS, null)
                            val script = AutoFillScriptBuilder.buildInjectScript(
                                deed = deed,
                                customMappings = matchingTemplate?.mappings.orEmpty(),
                                onlyFillEmpty = onlyFillEmpty
                            )
                            browserState.webView.evaluateJavascript(script) { raw ->
                                browserState.webView.postDelayed({
                                    browserState.webView.evaluateJavascript(SAFE_FIT_VISIBLE_MODAL_JS, null)
                                }, 180L)
                                onFillResult(AutoFillScriptBuilder.parseResult(raw))
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("autofill_now_button")
                ) {
                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (effectiveDeed == null) "Upload" else "Auto-Fill",
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
