package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.AppCheckTokenDiagnostic
import com.example.data.PortalPresets
import com.example.data.PortalTemplate
import com.example.data.clearManualAppCheckDebugToken
import com.example.data.getActiveAppCheckProviderLabel
import com.example.data.hasManualAppCheckDebugToken
import com.example.data.saveManualAppCheckDebugToken
import com.example.data.testAppCheckToken
import java.util.UUID
import kotlinx.coroutines.launch

@Composable
fun TemplatesSettingsScreen(
    userEmail: String,
    userDisplayName: String,
    templatesState: UiState<List<PortalTemplate>>,
    onSaveTemplate: (PortalTemplate, () -> Unit) -> Unit,
    onDeleteTemplate: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showAddDialog by remember { mutableStateOf(false) }
    var showDebugTokenDialog by remember { mutableStateOf(false) }
    var providerLabel by remember { mutableStateOf(getActiveAppCheckProviderLabel(context)) }
    var hasManualDebugToken by remember { mutableStateOf(hasManualAppCheckDebugToken(context)) }
    var isTestingAppCheck by remember { mutableStateOf(false) }
    var appCheckStatusText by remember { mutableStateOf<String?>(null) }
    var appCheckStatusOk by remember { mutableStateOf<Boolean?>(null) }

    if (showAddDialog) {
        AddTemplateDialog(
            onDismiss = { showAddDialog = false },
            onSave = { tpl ->
                onSaveTemplate(tpl) { showAddDialog = false }
            }
        )
    }

    if (showDebugTokenDialog) {
        DebugAppCheckTokenDialog(
            hasManualToken = hasManualDebugToken,
            onDismiss = { showDebugTokenDialog = false },
            onSaveToken = { token ->
                val saved = saveManualAppCheckDebugToken(context, token)
                providerLabel = getActiveAppCheckProviderLabel(context)
                hasManualDebugToken = hasManualAppCheckDebugToken(context)
                appCheckStatusText = if (saved) {
                    "Manual debug token saved. Close & reopen the app once, then tap 'Test Token'."
                } else {
                    "Could not save token."
                }
                appCheckStatusOk = if (saved) true else false
                showDebugTokenDialog = false
            },
            onResetRecaptcha = {
                clearManualAppCheckDebugToken(context)
                providerLabel = getActiveAppCheckProviderLabel(context)
                hasManualDebugToken = hasManualAppCheckDebugToken(context)
                appCheckStatusText = "Reset to reCAPTCHA Enterprise. Reopen app and tap 'Test Token'."
                appCheckStatusOk = null
                showDebugTokenDialog = false
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Templates & Account",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Custom selector rules for government portals",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { showAddDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("add_template_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Rule")
                    }
                }
            }

            // Bihar Bhumi 5-Tab Mutation Guide Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Bihar Bhumi Online Mutation Guide",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "1. Log in to biharbhumi.bihar.gov.in inside Auto-Fill tab.\n" +
                                "2. Open Application for Online Mutation.\n" +
                                "3. Keep \"Only Empty\" ON so your login Email & Mobile stay safe.\n" +
                                "4. Tap \"Auto-Fill Tab\" on Applicant Details, Plot Details, Buyer Details, Seller Details & Document Details.\n" +
                                "5. Verify every field and submit manually on the portal.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onOpenUrl(PortalPresets.BIHAR_BHUMI_URL) },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Open Bihar Bhumi")
                            }
                            OutlinedButton(
                                onClick = { onOpenUrl(PortalPresets.DEMO_URL) },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Try Demo")
                            }
                        }
                    }
                }
            }

            // Custom Templates List
            item {
                Text(
                    text = "Saved Field Mapping Templates",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            when (templatesState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = templatesState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    if (templatesState.data.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Rule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Text(
                                        text = "Built-in Bihar Bhumi & Hindi auto-matching is already active!",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Add a custom rule only if a specific portal uses unusual field IDs.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(templatesState.data, key = { it.id.ifBlank { it.hashCode().toString() } }) { tpl ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenUrl(tpl.url) }
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.Language,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = tpl.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${tpl.domain} • ${tpl.mappings.size} custom rule(s)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = { onOpenUrl(tpl.url) }) {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = "Open template URL",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(onClick = { onDeleteTemplate(tpl.id) }) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "Delete template",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Account Card
            item {
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val initial = (userDisplayName.firstOrNull() ?: userEmail.firstOrNull() ?: 'U').uppercaseChar()
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = initial.toString(),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userDisplayName.ifBlank { "Google Account" },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = userEmail.ifBlank { "Signed in" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Sign Out")
                        }
                    }
                }
            }

            // AI & App Check Diagnostics Card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "AI Extraction & App Check",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Provider: $providerLabel • v${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!appCheckStatusText.isNullOrBlank()) {
                            val bgColor = when (appCheckStatusOk) {
                                true -> MaterialTheme.colorScheme.secondaryContainer
                                false -> MaterialTheme.colorScheme.errorContainer
                                null -> MaterialTheme.colorScheme.surfaceVariant
                            }
                            val fgColor = when (appCheckStatusOk) {
                                true -> MaterialTheme.colorScheme.onSecondaryContainer
                                false -> MaterialTheme.colorScheme.onErrorContainer
                                null -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = bgColor,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = appCheckStatusText.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = fgColor,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (isTestingAppCheck) return@OutlinedButton
                                    scope.launch {
                                        isTestingAppCheck = true
                                        appCheckStatusText = "Checking App Check token..."
                                        appCheckStatusOk = null
                                        providerLabel = getActiveAppCheckProviderLabel(context)
                                        when (val result = testAppCheckToken(forceRefresh = true)) {
                                            is AppCheckTokenDiagnostic.Valid -> {
                                                appCheckStatusOk = true
                                                appCheckStatusText = result.summary
                                            }
                                            is AppCheckTokenDiagnostic.Failed -> {
                                                appCheckStatusOk = false
                                                appCheckStatusText = result.reason
                                            }
                                        }
                                        isTestingAppCheck = false
                                    }
                                },
                                enabled = !isTestingAppCheck,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("test_appcheck_button")
                            ) {
                                if (isTestingAppCheck) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text("Test Token")
                            }

                            if (BuildConfig.DEBUG) {
                                TextButton(
                                    onClick = { showDebugTokenDialog = true },
                                    modifier = Modifier.testTag("manage_debug_token_button")
                                ) {
                                    Text(if (hasManualDebugToken) "Edit Debug Token" else "Debug Token")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DebugAppCheckTokenDialog(
    hasManualToken: Boolean,
    onDismiss: () -> Unit,
    onSaveToken: (String) -> Unit,
    onResetRecaptcha: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var tokenInput by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var copiedNotice by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("App Check Debug Token") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Offline OCR works without this. Only if you want Cloud AI on a sideloaded APK, generate/copy this UUID and save it:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = {
                        tokenInput = it.take(120)
                        copiedNotice = false
                    },
                    label = { Text("Debug Secret UUID") },
                    placeholder = { Text("xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(tokenInput.trim()))
                            copiedNotice = true
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (copiedNotice) "Copied" else "Copy")
                    }
                    OutlinedButton(
                        onClick = {
                            tokenInput = UUID.randomUUID().toString()
                            copiedNotice = false
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New UUID")
                    }
                }
                if (hasManualToken) {
                    TextButton(onClick = onResetRecaptcha) {
                        Text("Reset to reCAPTCHA Enterprise")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveToken(tokenInput) },
                enabled = tokenInput.trim().length >= 8
            ) {
                Text("Save Token")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun AddTemplateDialog(
    onDismiss: () -> Unit,
    onSave: (PortalTemplate) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://") }
    var deedFieldKey by remember { mutableStateOf("buyerName") }
    var selectorHint by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Portal Mapping Rule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(120) },
                    label = { Text("Portal Name") },
                    placeholder = { Text("e.g. Bihar Bhumi Custom") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it.take(500) },
                    label = { Text("Portal URL") },
                    placeholder = { Text("https://biharbhumi.bihar.gov.in") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = deedFieldKey,
                    onValueChange = { deedFieldKey = it.take(80) },
                    label = { Text("Deed Field Key") },
                    placeholder = { Text("buyerName, plotOrSurveyNumber, registrationNumber") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = selectorHint,
                    onValueChange = { selectorHint = it.take(200) },
                    label = { Text("HTML Input ID / Name / CSS Selector") },
                    placeholder = { Text("#txtApplicantName or input[name='khesra']") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val mappings = if (deedFieldKey.isNotBlank() && selectorHint.isNotBlank()) {
                        mapOf(deedFieldKey.trim() to selectorHint.trim())
                    } else emptyMap()
                    onSave(
                        PortalTemplate(
                            name = name.trim(),
                            url = url.trim(),
                            mappings = mappings
                        )
                    )
                },
                enabled = name.isNotBlank() && url.isNotBlank()
            ) {
                Text("Save Rule")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
