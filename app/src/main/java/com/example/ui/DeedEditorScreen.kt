package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.DeedFieldCategory
import com.example.data.DeedFieldCatalog
import com.example.data.DeedPlotRow
import com.example.data.DeedType
import com.example.data.PortalPresets
import com.example.data.RegisteredDeed
import com.example.data.DeedParty
import com.example.data.TextFormatHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeedEditorScreen(
    deed: RegisteredDeed,
    isSaving: Boolean,
    onDeedChange: (RegisteredDeed) -> Unit,
    onBack: () -> Unit,
    onSave: (RegisteredDeed) -> Unit,
    onSaveAndFill: (RegisteredDeed, String) -> Unit,
    onDelete: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var draftPlots by remember(deed.id) { mutableStateOf(deed.parsedPlotRows()) }
    var draftBuyers by remember(deed.id) {
        mutableStateOf(deed.parsedBuyers().ifEmpty { listOf(DeedParty(role = "BUYER")) })
    }
    var draftSellers by remember(deed.id) {
        mutableStateOf(deed.parsedSellers().ifEmpty { listOf(DeedParty(role = "SELLER")) })
    }

    fun updatePlotRows(nextRows: List<DeedPlotRow>) {
        draftPlots = nextRows
        onDeedChange(deed.withPlotRows(nextRows))
    }

    fun updateParties(nextBuyers: List<DeedParty>, nextSellers: List<DeedParty>) {
        draftBuyers = nextBuyers
        draftSellers = nextSellers
        onDeedChange(deed.withParties(nextBuyers, nextSellers))
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Deed?") },
            text = { Text("This will permanently remove this extracted deed from your account.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete()
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (deed.id.isBlank()) "Review Extracted Deed" else "Edit Deed Details",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (deed.id.isNotBlank()) {
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("delete_deed_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Delete deed",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { onSave(deed) },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("save_deed_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Save")
                    }
                    Button(
                        onClick = { onSaveAndFill(deed, PortalPresets.BIHAR_BHUMI_URL) },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("save_and_autofill_button")
                    ) {
                        Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Fill on Bihar Bhumi", maxLines = 1)
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // AI verification notice banner
                if (deed.confidenceNotes.isNotBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Please Double-Check Before Filling",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = deed.confidenceNotes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }
                }

                // Title & Deed Type Card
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
                            Text(
                                text = "Deed Summary",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            OutlinedTextField(
                                value = deed.title,
                                onValueChange = { onDeedChange(deed.copy(title = it.take(140))) },
                                label = { Text("Display Title") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("deed_title_input")
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DeedType.entries.forEach { type ->
                                    FilterChip(
                                        selected = deed.parsedType == type,
                                        onClick = { onDeedChange(deed.copy(deedType = type.name)) },
                                        label = { Text(type.shortLabel) }
                                    )
                                }
                            }
                            if (deed.sourceFileName.isNotBlank()) {
                                Text(
                                    text = "Source: ${deed.sourceFileName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val formatted = TextFormatHelper.formatDeedForPortal(deed, uppercaseNames = true)
                                        draftPlots = formatted.parsedPlotRows()
                                        draftBuyers = formatted.parsedBuyers().ifEmpty { listOf(DeedParty(role = "BUYER")) }
                                        draftSellers = formatted.parsedSellers().ifEmpty { listOf(DeedParty(role = "SELLER")) }
                                        onDeedChange(formatted)
                                        Toast.makeText(context, "Converted Hindi → English & formatted names/addresses", Toast.LENGTH_SHORT).show()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("format_hi_en_button")
                                ) {
                                    Icon(Icons.Filled.Translate, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("HI → EN & Format", maxLines = 1, softWrap = false)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val cleaned = TextFormatHelper.formatDeedForPortal(deed, uppercaseNames = false)
                                        draftPlots = cleaned.parsedPlotRows()
                                        draftBuyers = cleaned.parsedBuyers().ifEmpty { listOf(DeedParty(role = "BUYER")) }
                                        draftSellers = cleaned.parsedSellers().ifEmpty { listOf(DeedParty(role = "SELLER")) }
                                        onDeedChange(cleaned)
                                        Toast.makeText(context, "Title-case formatting applied", Toast.LENGTH_SHORT).show()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("format_title_case_button")
                                ) {
                                    Text("Title Case", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }

                // Grouped fields (Joint Buyers & Sellers use unified multi-party cards)
                DeedFieldCategory.entries.forEach { category ->
                    if (category == DeedFieldCategory.PARTIES) {
                        item(key = "JOINT_SELLERS") {
                            JointPartiesEditorCard(
                                title = "Sellers / Vendors (${draftSellers.size})",
                                subtitle = "Seller 1 fills the main form; co-sellers appear in Quick-Copy.",
                                addButtonLabel = "Add Seller",
                                addButtonTestTag = "add_seller_button",
                                roleLabel = "Seller",
                                includeContactFields = false,
                                parties = draftSellers,
                                onPartiesChange = { next -> updateParties(draftBuyers, next) },
                                onCopy = { label, value -> copyToClipboard(context, label, value) }
                            )
                        }
                        item(key = "JOINT_BUYERS") {
                            JointPartiesEditorCard(
                                title = "Buyers / Vendees (${draftBuyers.size})",
                                subtitle = "Buyer 1 fills the main form; co-buyers appear in Quick-Copy.",
                                addButtonLabel = "Add Buyer",
                                addButtonTestTag = "add_buyer_button",
                                roleLabel = "Buyer",
                                includeContactFields = true,
                                parties = draftBuyers,
                                onPartiesChange = { next -> updateParties(next, draftSellers) },
                                onCopy = { label, value -> copyToClipboard(context, label, value) }
                            )
                        }
                    } else {
                        val fields = DeedFieldCatalog.fields.filter { it.category == category }
                        item(key = category.name) {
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
                                    Text(
                                        text = category.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    fields.forEach { meta ->
                                        val value = deed.fieldValue(meta.key)
                                        OutlinedTextField(
                                            value = value,
                                            onValueChange = { next ->
                                                onDeedChange(deed.withFieldValue(meta.key, next.take(meta.maxLen)))
                                            },
                                            label = { Text(meta.label) },
                                            singleLine = !meta.isMultiline,
                                            minLines = if (meta.isMultiline) 2 else 1,
                                            maxLines = if (meta.isMultiline) 4 else 1,
                                            trailingIcon = {
                                                if (value.isNotBlank()) {
                                                    IconButton(
                                                        onClick = {
                                                            copyToClipboard(context, meta.label, value)
                                                        }
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.ContentCopy,
                                                            contentDescription = "Copy ${meta.label}",
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Multi-Plot Table Editor for Bihar Bhumi Plot Details Popup
                item(key = "MULTI_PLOT_ROWS") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Plot Details Table (${draftPlots.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Auto-fills Bihar Bhumi Acre, Decimal & Boundaries by Khata / Khesra.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = { updatePlotRows(draftPlots + DeedPlotRow()) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("add_plot_row_button")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Plot", maxLines = 1)
                                }
                            }

                            if (draftPlots.isEmpty()) {
                                Text(
                                    text = "No plot table rows yet. Re-scan a deed PDF/photo or tap Add Plot to enter rows manually.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                draftPlots.forEachIndexed { index, row ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "Row ${index + 1}" + if (row.khesraNumber.isNotBlank()) " • Khesra ${row.khesraNumber}" else "",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                IconButton(
                                                    onClick = {
                                                        updatePlotRows(draftPlots.filterIndexed { i, _ -> i != index })
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.DeleteOutline,
                                                        contentDescription = "Remove plot row ${index + 1}",
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }

                                            fun patch(transform: (DeedPlotRow) -> DeedPlotRow) {
                                                updatePlotRows(
                                                    draftPlots.mapIndexed { i, item ->
                                                        if (i == index) transform(item) else item
                                                    }
                                                )
                                            }

                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedTextField(
                                                    value = row.khataNumber,
                                                    onValueChange = { v -> patch { it.copy(khataNumber = v.take(60)) } },
                                                    label = { Text("Khata") },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                OutlinedTextField(
                                                    value = row.khesraNumber,
                                                    onValueChange = { v -> patch { it.copy(khesraNumber = v.take(80)) } },
                                                    label = { Text("Khesra") },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedTextField(
                                                    value = row.transactedAreaAcre,
                                                    onValueChange = { v -> patch { it.copy(transactedAreaAcre = v.take(32)) } },
                                                    label = { Text("Acre (एकड़)") },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                OutlinedTextField(
                                                    value = row.transactedAreaDecimal,
                                                    onValueChange = { v -> patch { it.copy(transactedAreaDecimal = v.take(32)) } },
                                                    label = { Text("Decimal (डिसमील)") },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedTextField(
                                                    value = row.boundaryNorth,
                                                    onValueChange = { v -> patch { it.copy(boundaryNorth = v.take(160)) } },
                                                    label = { Text("North (उत्तर)") },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                OutlinedTextField(
                                                    value = row.boundarySouth,
                                                    onValueChange = { v -> patch { it.copy(boundarySouth = v.take(160)) } },
                                                    label = { Text("South (दक्षिण)") },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedTextField(
                                                    value = row.boundaryEast,
                                                    onValueChange = { v -> patch { it.copy(boundaryEast = v.take(160)) } },
                                                    label = { Text("East (पूर्व)") },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                OutlinedTextField(
                                                    value = row.boundaryWest,
                                                    onValueChange = { v -> patch { it.copy(boundaryWest = v.take(160)) } },
                                                    label = { Text("West (पश्चिम)") },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(8.dp)) }
            }
        }
    }
}

@Composable
private fun JointPartiesEditorCard(
    title: String,
    subtitle: String,
    addButtonLabel: String,
    addButtonTestTag: String,
    roleLabel: String,
    includeContactFields: Boolean,
    parties: List<DeedParty>,
    onPartiesChange: (List<DeedParty>) -> Unit,
    onCopy: (String, String) -> Unit
) {
    val roleKey = if (roleLabel.equals("Seller", ignoreCase = true)) "SELLER" else "BUYER"
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = {
                        if (parties.size < 10) {
                            onPartiesChange(parties + DeedParty(role = roleKey))
                        }
                    },
                    enabled = parties.size < 10,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag(addButtonTestTag)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(addButtonLabel, maxLines = 1, softWrap = false)
                }
            }

            parties.forEachIndexed { index, party ->
                fun patch(transform: (DeedParty) -> DeedParty) {
                    onPartiesChange(
                        parties.mapIndexed { i, item ->
                            if (i == index) transform(item).copy(role = roleKey) else item
                        }
                    )
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "$roleLabel ${index + 1}" +
                                    if (index == 0) " (Primary)" else "" +
                                    if (party.name.isNotBlank()) " • ${party.name.take(24)}" else "",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            if (parties.size > 1) {
                                IconButton(
                                    onClick = {
                                        onPartiesChange(parties.filterIndexed { i, _ -> i != index })
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Remove $roleLabel ${index + 1}",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = party.name,
                            onValueChange = { v -> patch { it.copy(name = v.take(200)) } },
                            label = { Text("$roleLabel Name") },
                            singleLine = true,
                            trailingIcon = {
                                if (party.name.isNotBlank()) {
                                    IconButton(onClick = { onCopy("$roleLabel ${index + 1} Name", party.name) }) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy $roleLabel ${index + 1} Name", modifier = Modifier.size(18.dp))
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = party.fatherOrSpouse,
                                onValueChange = { v -> patch { it.copy(fatherOrSpouse = v.take(200)) } },
                                label = { Text("Father / Spouse") },
                                singleLine = true,
                                modifier = Modifier.weight(1.4f)
                            )
                            OutlinedTextField(
                                value = party.relation,
                                onValueChange = { v -> patch { it.copy(relation = v.take(40)) } },
                                label = { Text("Relation") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = party.pan,
                                onValueChange = { v -> patch { it.copy(pan = v.take(40).uppercase()) } },
                                label = { Text("PAN") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            if (includeContactFields) {
                                OutlinedTextField(
                                    value = party.mobile,
                                    onValueChange = { v -> patch { it.copy(mobile = v.take(20)) } },
                                    label = { Text("Mobile") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        if (includeContactFields && index == 0) {
                            OutlinedTextField(
                                value = party.email,
                                onValueChange = { v -> patch { it.copy(email = v.take(120)) } },
                                label = { Text("Email (Primary Applicant)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        OutlinedTextField(
                            value = party.address,
                            onValueChange = { v -> patch { it.copy(address = v.take(600)) } },
                            label = { Text("$roleLabel Address") },
                            minLines = 2,
                            maxLines = 4,
                            trailingIcon = {
                                if (party.address.isNotBlank()) {
                                    IconButton(onClick = { onCopy("$roleLabel ${index + 1} Address", party.address) }) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy $roleLabel ${index + 1} Address", modifier = Modifier.size(18.dp))
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

internal fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}
