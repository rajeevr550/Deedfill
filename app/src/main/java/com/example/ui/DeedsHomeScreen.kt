package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DeedExtractionInput
import com.example.data.DeedFieldCatalog
import com.example.data.DeedType
import com.example.data.PortalPresets
import com.example.data.RegisteredDeed

@Composable
fun DeedsHomeScreen(
    deedsState: UiState<List<RegisteredDeed>>,
    extractionState: ExtractionState,
    onUploadPdfOrImage: (DeedExtractionInput, Boolean) -> Unit,
    onRetryWithOfflineOcr: () -> Unit,
    onDismissExtractionError: () -> Unit,
    onManualAdd: () -> Unit,
    onEditDeed: (RegisteredDeed) -> Unit,
    onAutoFillDeed: (RegisteredDeed, String) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedTypeFilter by remember { mutableStateOf<DeedType?>(null) }
    var showPdfTools by remember { mutableStateOf(false) }
    var showScanner by remember { mutableStateOf(false) }
    var preferOfflineOcr by remember { mutableStateOf(false) }

    if (showPdfTools) {
        PdfToolsSheet(onDismiss = { showPdfTools = false })
    }
    if (showScanner) {
        DocumentScannerSheet(
            onScanWithAi = { uris ->
                onUploadPdfOrImage(DeedExtractionInput.Images(uris), preferOfflineOcr)
            },
            onDismiss = { showScanner = false }
        )
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri).orEmpty()
            if (mime.startsWith("image/")) {
                onUploadPdfOrImage(DeedExtractionInput.Images(listOf(uri)), preferOfflineOcr)
            } else {
                onUploadPdfOrImage(DeedExtractionInput.PdfFile(uri), preferOfflineOcr)
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onUploadPdfOrImage(DeedExtractionInput.Images(uris), preferOfflineOcr)
        }
    }

    // Extraction progress or error dialog
    when (extractionState) {
        is ExtractionState.Working -> {
            AlertDialog(
                onDismissRequest = {},
                confirmButton = {},
                title = {
                    Text(
                        text = "Reading Registered Deed",
                        style = MaterialTheme.typography.headlineMedium
                    )
                },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                        Column {
                            Text(
                                text = extractionState.statusMessage,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Extracting English & Hindi fields for Bihar Bhumi...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            )
        }
        is ExtractionState.Error -> {
            AlertDialog(
                onDismissRequest = onDismissExtractionError,
                icon = {
                    Icon(
                        imageVector = Icons.Filled.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                },
                title = { Text("Could Not Read Deed") },
                text = { Text(extractionState.message) },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = {
                                onDismissExtractionError()
                                onManualAdd()
                            }
                        ) {
                            Text("Enter Manually")
                        }
                        TextButton(onClick = onDismissExtractionError) {
                            Text("OK")
                        }
                    }
                },
                confirmButton = {
                    if (extractionState.canUseOfflineOcr) {
                        Button(
                            onClick = onRetryWithOfflineOcr,
                            modifier = Modifier.testTag("retry_offline_ocr_button")
                        ) {
                            Text("Offline OCR")
                        }
                    }
                }
            )
        }
        ExtractionState.Idle -> Unit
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
            // Masthead
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp)
                    ) {
                        Text(
                            text = "DeedFill",
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                        Text(
                            text = "Registered Deed → Bihar Bhumi Auto-Fill",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { showPdfTools = true },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("open_pdf_tools_home_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Compress,
                                contentDescription = "PDF merge and compress tool",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(text = "PDF", maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = onManualAdd,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("add_manual_deed_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Manual",
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // Hero Upload Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    shadowElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.tertiary
                                    )
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.Description,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Upload Registered Deed",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Text(
                                        text = "PDF or up to 6 page photos (Hindi / English)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.86f)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { showScanner = true },
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.onPrimary,
                                        contentColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("open_camera_scanner_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CameraAlt,
                                        contentDescription = "Open camera document scanner",
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Scan", maxLines = 1, softWrap = false)
                                }
                                Button(
                                    onClick = {
                                        pdfPicker.launch(arrayOf("application/pdf", "image/*"))
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("upload_pdf_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PictureAsPdf,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("PDF", maxLines = 1, softWrap = false)
                                }
                                Button(
                                    onClick = {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f),
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("upload_photos_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PhotoLibrary,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Photos", maxLines = 1, softWrap = false)
                                }
                            }

                            val heroChipColors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
                                labelColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.92f),
                                selectedContainerColor = MaterialTheme.colorScheme.onPrimary,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            )
                            val heroChipBorder = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = false,
                                borderColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.40f),
                                selectedBorderColor = MaterialTheme.colorScheme.onPrimary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(
                                    selected = !preferOfflineOcr,
                                    onClick = { preferOfflineOcr = false },
                                    label = { Text("Cloud AI", maxLines = 1) },
                                    colors = heroChipColors,
                                    border = heroChipBorder,
                                    modifier = Modifier.testTag("mode_cloud_ai_chip")
                                )
                                FilterChip(
                                    selected = preferOfflineOcr,
                                    onClick = { preferOfflineOcr = true },
                                    label = { Text("Offline OCR (Device)", maxLines = 1) },
                                    colors = heroChipColors,
                                    border = heroChipBorder,
                                    modifier = Modifier.testTag("mode_offline_ocr_chip")
                                )
                            }
                        }
                    }
                }
            }

            // Search & Filters
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search buyer, seller, khasra or deed no.") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("deed_search_input")
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedTypeFilter == null,
                        onClick = { selectedTypeFilter = null },
                        label = { Text("All Deeds") }
                    )
                    DeedType.entries.take(5).forEach { type ->
                        FilterChip(
                            selected = selectedTypeFilter == type,
                            onClick = {
                                selectedTypeFilter = if (selectedTypeFilter == type) null else type
                            },
                            label = { Text(type.shortLabel) }
                        )
                    }
                }
            }

            // Deeds list content
            when (deedsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = deedsState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    val q = searchQuery.trim().lowercase()
                    val filtered = deedsState.data.filter { deed ->
                        val typeOk = selectedTypeFilter == null || deed.parsedType == selectedTypeFilter
                        val searchOk = q.isEmpty() ||
                            deed.title.lowercase().contains(q) ||
                            deed.buyerName.lowercase().contains(q) ||
                            deed.sellerName.lowercase().contains(q) ||
                            deed.registrationNumber.lowercase().contains(q) ||
                            deed.plotOrSurveyNumber.lowercase().contains(q) ||
                            deed.khataOrGataNumber.lowercase().contains(q) ||
                            deed.wardOrVillage.lowercase().contains(q) ||
                            deed.partiesJson.lowercase().contains(q)
                        typeOk && searchOk
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyDeedsState(
                                hasSearch = searchQuery.isNotBlank() || selectedTypeFilter != null,
                                onUploadClick = {
                                    pdfPicker.launch(arrayOf("application/pdf", "image/*"))
                                }
                            )
                        }
                    } else {
                        items(filtered, key = { it.id.ifBlank { it.hashCode().toString() } }) { deed ->
                            DeedSummaryCard(
                                deed = deed,
                                onEdit = { onEditDeed(deed) },
                                onFillBiharBhumi = {
                                    onAutoFillDeed(deed, PortalPresets.BIHAR_BHUMI_URL)
                                },
                                onTryDemo = {
                                    onAutoFillDeed(deed, PortalPresets.DEMO_URL)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeedSummaryCard(
    deed: RegisteredDeed,
    onEdit: () -> Unit,
    onFillBiharBhumi: () -> Unit,
    onTryDemo: () -> Unit
) {
    val populated = remember(deed) { deed.populatedFieldCount() }
    val total = DeedFieldCatalog.fields.size

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .testTag("deed_card_${deed.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = deed.parsedType.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = "$populated/$total fields",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Text(
                text = deed.title.ifBlank { deed.parsedType.label },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (deed.registrationNumber.isNotBlank() || deed.registrationDate.isNotBlank()) {
                Text(
                    text = listOfNotNull(
                        deed.registrationNumber.takeIf { it.isNotBlank() }?.let { "Reg: $it" },
                        deed.registrationDate.takeIf { it.isNotBlank() }
                    ).joinToString("  •  "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (deed.buyerName.isNotBlank() || deed.sellerName.isNotBlank()) {
                val extraSellers = (deed.parsedSellers().size - 1).coerceAtLeast(0)
                val extraBuyers = (deed.parsedBuyers().size - 1).coerceAtLeast(0)
                val sellerDisplay = deed.sellerName.ifBlank { "Seller" } + if (extraSellers > 0) " +$extraSellers" else ""
                val buyerDisplay = deed.buyerName.ifBlank { "Buyer" } + if (extraBuyers > 0) " +$extraBuyers" else ""
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = sellerDisplay,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "to",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = buyerDisplay,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }

            val landMeta = listOfNotNull(
                deed.khataOrGataNumber.takeIf { it.isNotBlank() }?.let { "Khata $it" },
                deed.plotOrSurveyNumber.takeIf { it.isNotBlank() }?.let { "Khesra/Plot $it" },
                deed.wardOrVillage.takeIf { it.isNotBlank() },
                deed.considerationAmount.takeIf { it.isNotBlank() }?.let { "₹$it" }
            ).joinToString(" • ")

            if (landMeta.isNotBlank()) {
                Text(
                    text = landMeta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onFillBiharBhumi,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("fill_bihar_bhumi_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoFixHigh,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Bihar Bhumi Fill", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onTryDemo,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Demo")
                }
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Edit deed fields",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyDeedsState(
    hasSearch: Boolean,
    onUploadClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_deeds),
            contentDescription = "Empty deed vault",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .height(170.dp)
                .clip(RoundedCornerShape(20.dp))
        )
        Text(
            text = if (hasSearch) "No matching deeds found" else "Upload Your First Registered Deed",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = if (hasSearch) {
                "Try clearing the search filter or deed type chip."
            } else {
                "Upload a PDF or photo of your registry deed (बैनामा / केवाला). DeedFill reads it automatically and fills Bihar Bhumi Online Mutation for you."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        if (!hasSearch) {
            Button(
                onClick = onUploadClick,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Upload Deed PDF / Image")
            }
        }
    }
}
