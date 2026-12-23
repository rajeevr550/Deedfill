package com.example.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Refresh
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
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer
import kotlin.math.roundToInt

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

// Unlocks full zoom out & in with true desktop width (1180px) so wide Bihar Bhumi tables fit completely on phone screens
private const val UNLOCK_ZOOM_JS_DESKTOP = """
(function() {
  try {
    var meta = document.querySelector('meta[name="viewport"]');
    if (!meta) {
      meta = document.createElement('meta');
      meta.name = 'viewport';
      document.head.appendChild(meta);
    }
    meta.setAttribute('content', 'width=1180, minimum-scale=0.1, maximum-scale=5.0, user-scalable=yes');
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
    if (window.__deedfillFixPopups) window.__deedfillFixPopups();
  } catch (e) {}
})();
"""

// Prevents Bihar Bhumi Plot Details popups/modals & wide tables from clipping off the left, top, or right edges
private const val FIX_MODAL_OVERFLOW_JS = """
(function() {
  try {
    if (!document.getElementById('deedfill-modal-fix')) {
      var style = document.createElement('style');
      style.id = 'deedfill-modal-fix';
      style.textContent = [
        'html, body { overflow-x: auto !important; }',
        '.deedfill-table-scroll { display: block !important; width: 100% !important; max-width: 100% !important; overflow-x: auto !important; overflow-y: visible !important; -webkit-overflow-scrolling: touch !important; box-sizing: border-box !important; }',
        '.deedfill-modal-clamped { left: 2% !important; right: 2% !important; width: 96% !important; max-width: 96% !important; margin-left: 0 !important; margin-right: 0 !important; transform: none !important; box-sizing: border-box !important; overflow-x: auto !important; overflow-y: auto !important; -webkit-overflow-scrolling: touch !important; }',
        '.deedfill-plot-table { min-width: 940px !important; width: 100% !important; border-collapse: collapse !important; }',
        '.deedfill-plot-table th, .deedfill-plot-table td { padding: 6px 6px !important; vertical-align: middle !important; }',
        '.deedfill-plot-table input[type="text"], .deedfill-plot-table input[type="number"], .deedfill-plot-table input:not([type]) { min-width: 78px !important; width: 100% !important; box-sizing: border-box !important; font-size: 13px !important; }'
      ].join('\n');
      (document.head || document.documentElement).appendChild(style);
    }

    function fixPopups() {
      try {
        var tables = document.querySelectorAll('table');
        for (var i = 0; i < tables.length; i++) {
          var tbl = tables[i];
          var txt = (tbl.innerText || tbl.textContent || '');
          var isWideBiharTable = (
            (txt.indexOf('खाता') !== -1 || txt.indexOf('खेसरा') !== -1) &&
            (txt.indexOf('चौहद्दी') !== -1 || txt.indexOf('Transacted') !== -1 || txt.indexOf('डिसमील') !== -1 || txt.indexOf('क्रम संख्या') !== -1)
          );
          if (!isWideBiharTable) continue;

          tbl.classList.add('deedfill-plot-table');

          // Wrap wide table in a smooth horizontal scroll box if not already wrapped
          var p = tbl.parentElement;
          if (p && !p.classList.contains('deedfill-table-scroll')) {
            var wrap = document.createElement('div');
            wrap.className = 'deedfill-table-scroll';
            p.insertBefore(wrap, tbl);
            wrap.appendChild(tbl);
          }

          // Walk up ancestors to un-clip any modal/popup container pushed past left/top/right edges
          var cur = tbl.parentElement;
          var depth = 0;
          while (cur && cur !== document.body && cur !== document.documentElement && depth < 7) {
            var cs = window.getComputedStyle(cur);
            if (cs.position === 'fixed' || cs.position === 'absolute') {
              cur.classList.add('deedfill-modal-clamped');
              var parsedTop = parseFloat(cs.top);
              if (isNaN(parsedTop) || parsedTop < 10) {
                cur.style.setProperty('top', '12px', 'important');
              }
              cur.style.setProperty('margin-top', '0', 'important');
              cur.style.setProperty('max-height', 'calc(92vh)', 'important');
            } else if (cs.overflow === 'hidden' || cs.overflowX === 'hidden' || cs.overflowY === 'hidden') {
              cur.style.setProperty('overflow-x', 'auto', 'important');
              cur.style.setProperty('overflow-y', 'auto', 'important');
            }
            cur = cur.parentElement;
            depth++;
          }
        }

        // General safety net: any large fixed/absolute modal dialog shifted off left/top edge
        var els = document.querySelectorAll('div, section, form');
        for (var j = 0; j < els.length; j++) {
          var el = els[j];
          if (el.id === 'deedfill-toast' || el.classList.contains('deedfill-modal-clamped')) continue;
          var st = el.style;
          if (!st || (!st.position && !st.left && !st.marginLeft)) continue;
          var comp = window.getComputedStyle(el);
          if ((comp.position === 'fixed' || comp.position === 'absolute') && el.offsetWidth >= 320 && el.offsetHeight >= 120) {
            var rect = el.getBoundingClientRect();
            if (rect.left < -4 || rect.top < -4 || (comp.marginLeft && parseFloat(comp.marginLeft) < -20)) {
              el.classList.add('deedfill-modal-clamped');
              el.style.setProperty('top', '12px', 'important');
              el.style.setProperty('margin-top', '0', 'important');
              el.style.setProperty('max-height', 'calc(92vh)', 'important');
            }
          }
        }
      } catch (e) {}
    }

    window.__deedfillFixPopups = fixPopups;
    fixPopups();

    if (!window.__deedfillPopupObserver && document.body && window.MutationObserver) {
      var timer = null;
      var obs = new MutationObserver(function() {
        if (timer) clearTimeout(timer);
        timer = setTimeout(fixPopups, 90);
      });
      obs.observe(document.body, { childList: true, subtree: true, attributes: true, attributeFilter: ['style', 'class'] });
      window.__deedfillPopupObserver = obs;
    }
  } catch (e) {}
})();
"""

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

    // CRITICAL: Must use Activity context (not applicationContext) so <select> dropdown popups and dialogs can open!
    @SuppressLint("SetJavaScriptEnabled")
    val webView: WebView = WebView(context.findActivity() ?: context).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = false
        settings.allowContentAccess = false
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
        webChromeClient = WebChromeClient()

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)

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
                // Apply true desktop viewport (1180px) so the full Bihar Bhumi form fits horizontally
                val vpJs = if (desktopMode) UNLOCK_ZOOM_JS_DESKTOP else UNLOCK_ZOOM_JS_MOBILE
                view?.evaluateJavascript(vpJs, null)
                view?.evaluateJavascript(FIX_MODAL_OVERFLOW_JS, null)
                view?.evaluateJavascript(buildCssZoomJs(zoomPercent), null)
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
        var attempts = 0
        while (webView.canZoomOut() && attempts < 10) {
            webView.zoomOut()
            attempts++
        }
        onPageStateChanged?.invoke()
    }

    fun destroy() {
        onPageStateChanged = null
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

    // Keep UI synced with live persistent WebView state
    LaunchedEffect(browserState) {
        browserState.onPageStateChanged = {
            isPageLoading = browserState.isLoading
            zoomPercent = browserState.zoomPercent
            if (browserState.currentUrl.isNotBlank() && browserState.currentUrl != "about:blank") {
                urlText = browserState.currentUrl
            }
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
                    flat + plotItems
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
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                Text(
                                    text = "${zoomPercent}% • Fit",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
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
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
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
                                text = if (isExpandedView) "Toolbar" else "Full View",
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
                            browserState.webView.evaluateJavascript(FIX_MODAL_OVERFLOW_JS, null)
                            val script = AutoFillScriptBuilder.buildInjectScript(
                                deed = deed,
                                customMappings = matchingTemplate?.mappings.orEmpty(),
                                onlyFillEmpty = onlyFillEmpty
                            )
                            browserState.webView.evaluateJavascript(script) { raw ->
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
