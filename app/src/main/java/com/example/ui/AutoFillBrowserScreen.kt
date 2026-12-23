package com.example.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AutoFillBrowserScreen(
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
    var urlText by remember(targetUrl) { mutableStateOf(targetUrl) }
    var activeLoadedUrl by remember { mutableStateOf("") }
    var isPageLoading by remember { mutableStateOf(false) }
    var desktopMode by remember { mutableStateOf(true) }
    var onlyFillEmpty by remember { mutableStateOf(true) }
    var showDeedMenu by remember { mutableStateOf(false) }
    var showCopySheet by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val effectiveDeed = selectedDeed ?: deeds.firstOrNull()
    val matchingTemplate = remember(targetUrl, templates) {
        val domain = DeedRepository.extractDomain(targetUrl)
        if (domain.isBlank()) null
        else templates.firstOrNull {
            val td = it.domain.lowercase().removePrefix("www.")
            td.isNotBlank() && (domain == td || domain.endsWith(".$td"))
        }
    }

    LaunchedEffect(targetUrl, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (targetUrl != activeLoadedUrl) {
            activeLoadedUrl = targetUrl
            if (targetUrl == PortalPresets.DEMO_URL) {
                wv.loadDataWithBaseURL(
                    PortalPresets.DEMO_URL,
                    DemoPortalHtml.content,
                    "text/html",
                    "UTF-8",
                    null
                )
            } else if (DeedRepository.normalizeHttpUrl(targetUrl) != null) {
                wv.loadUrl(targetUrl)
            }
        }
    }

    LaunchedEffect(desktopMode, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        wv.settings.userAgentString = if (desktopMode) DESKTOP_USER_AGENT else null
        wv.settings.useWideViewPort = true
        wv.settings.loadWithOverviewMode = true
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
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
                    DeedFieldCatalog.fields.mapNotNull { meta ->
                        val v = effectiveDeed.fieldValue(meta.key).trim()
                        if (v.isNotEmpty()) meta to v else null
                    }
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(populated, key = { it.first.key }) { (meta, value) ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    copyToClipboard(context, meta.label, value)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = meta.label,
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
                                    contentDescription = "Copy ${meta.label}",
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
        // Top Browser Toolbar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Active Deed selector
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
                            webViewRef?.reload()
                        },
                        label = { Text("Desktop") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.DesktopWindows,
                                contentDescription = "Toggle desktop site mode",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }

                // URL bar + nav controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = { webViewRef?.goBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    OutlinedTextField(
                        value = urlText,
                        onValueChange = { urlText = it },
                        placeholder = { Text("Enter website URL...") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { onNavigateUrl(urlText) }),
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
                        if (urlText != targetUrl) {
                            onNavigateUrl(urlText)
                        } else {
                            webViewRef?.reload()
                        }
                    }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Load or reload page")
                    }
                    IconButton(onClick = { webViewRef?.goForward() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Forward")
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
                            },
                            label = { Text(preset.name, maxLines = 1) }
                        )
                    }
                }
            }
        }

        if (isPageLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        // Auto-Fill Result Banner
        AnimatedVisibility(visible = lastResult != null) {
            val res = lastResult
            if (res != null) {
                Surface(
                    color = if (res.error == null && res.filledCount > 0) EmeraldSuccessContainer else MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = if (res.error == null && res.filledCount > 0) EmeraldSuccess else MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = res.error ?: if (res.filledCount > 0) {
                                    "Filled ${res.filledCount} field(s) on this tab"
                                } else {
                                    "No matching empty fields found on this page — use Copy Fields or save a custom mapping"
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (res.error == null && res.filledCount > 0) EmeraldSuccess else MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            if (res.matchedLabels.isNotEmpty()) {
                                Text(
                                    text = res.matchedLabels.joinToString(", "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(onClick = onDismissResult) {
                            Icon(Icons.Filled.Close, contentDescription = "Dismiss")
                        }
                    }
                }
            }
        }

        // Hardened WebView Viewport
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("autofill_webview"),
            factory = { ctx ->
                WebView(ctx).apply {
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
                    settings.userAgentString = if (desktopMode) DESKTOP_USER_AGENT else null

                    // Keep Bihar Bhumi login session cookies active inside the WebView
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
                            isPageLoading = true
                            if (!url.isNullOrBlank() && url != "about:blank") {
                                urlText = url
                            }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            isPageLoading = false
                        }
                    }
                    webViewRef = this
                }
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
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = onlyFillEmpty,
                    onClick = { onlyFillEmpty = !onlyFillEmpty },
                    label = { Text("Only Empty") }
                )
                OutlinedButton(
                    onClick = { showCopySheet = true },
                    enabled = effectiveDeed != null,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("copy_fields_sheet_button")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy")
                }
                Button(
                    onClick = {
                        val wv = webViewRef
                        val deed = effectiveDeed
                        if (deed == null) {
                            onGoUploadDeed()
                        } else if (wv != null) {
                            val script = AutoFillScriptBuilder.buildInjectScript(
                                deed = deed,
                                customMappings = matchingTemplate?.mappings.orEmpty(),
                                onlyFillEmpty = onlyFillEmpty
                            )
                            wv.evaluateJavascript(script) { raw ->
                                onFillResult(AutoFillScriptBuilder.parseResult(raw))
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("autofill_now_button")
                ) {
                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (effectiveDeed == null) "Upload Deed" else "Auto-Fill Tab",
                        maxLines = 1
                    )
                }
            }
        }
    }
}
