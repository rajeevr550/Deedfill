package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.DocumentScannerHelper
import com.example.data.PdfBuildResult
import com.example.data.PdfSizePreset
import com.example.data.PdfToolHelper
import com.example.data.ScanFilterMode
import com.example.data.ScannedPage
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentScannerSheet(
    onScanWithAi: (List<Uri>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var pages by remember { mutableStateOf<List<ScannedPage>>(emptyList()) }
    var selectedIndex by remember { mutableIntStateOf(0) }
    var pendingCaptureFile by remember { mutableStateOf<File?>(null) }
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }
    var permissionDenied by remember { mutableStateOf(false) }
    var isEnhancing by remember { mutableStateOf(false) }
    var isBuildingPdf by remember { mutableStateOf(false) }
    var pdfResult by remember { mutableStateOf<PdfBuildResult?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var thumbs by remember { mutableStateOf<Map<String, Bitmap>>(emptyMap()) }

    val selectedPage = pages.getOrNull(selectedIndex)

    LaunchedEffect(selectedPage?.enhancedFile?.absolutePath) {
        val file = selectedPage?.enhancedFile
        previewBitmap = if (file != null) {
            DocumentScannerHelper.decodeThumbnail(file)
        } else null
    }

    LaunchedEffect(pages) {
        val next = thumbs.toMutableMap()
        var changed = false
        for (p in pages) {
            val key = "${p.id}_${p.enhancedFile.name}"
            if (!next.containsKey(key)) {
                DocumentScannerHelper.decodeThumbnail(p.enhancedFile)?.let {
                    next[key] = it
                    changed = true
                }
            }
        }
        if (changed) thumbs = next
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { destUri ->
        val res = pdfResult
        if (destUri != null && res != null) {
            scope.launch {
                PdfToolHelper.copyFileToUri(context, res.outputFile, destUri)
                    .onSuccess {
                        Toast.makeText(
                            context,
                            "Scanned PDF saved (${PdfToolHelper.formatFileSize(res.compressedBytes)})",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    .onFailure { err ->
                        Toast.makeText(context, "Save failed: ${err.message}", Toast.LENGTH_LONG).show()
                    }
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val rawFile = pendingCaptureFile
        val rawUri = pendingCaptureUri
        pendingCaptureFile = null
        pendingCaptureUri = null
        if (success && rawFile != null && rawUri != null && rawFile.exists() && rawFile.length() > 0L) {
            val pageId = UUID.randomUUID().toString().take(8)
            isEnhancing = true
            errorMsg = null
            pdfResult = null
            scope.launch {
                val enhanced = DocumentScannerHelper.renderEnhancedPage(
                    context = context,
                    rawFile = rawFile,
                    pageId = pageId,
                    filterMode = ScanFilterMode.CRISP_COLOR,
                    rotationDegrees = 0,
                    cropPercent = 0
                )
                isEnhancing = false
                enhanced.onSuccess { (enhFile, enhUri) ->
                    val newPage = ScannedPage(
                        id = pageId,
                        rawUri = rawUri,
                        rawFile = rawFile,
                        enhancedUri = enhUri,
                        enhancedFile = enhFile,
                        filterMode = ScanFilterMode.CRISP_COLOR
                    )
                    val updated = pages + newPage
                    pages = updated
                    selectedIndex = updated.lastIndex
                }.onFailure { err ->
                    errorMsg = err.message ?: "Could not process captured photo"
                }
            }
        } else {
            DocumentScannerHelper.deleteSafely(rawFile)
        }
    }

    fun launchCameraCapture() {
        if (pages.size >= 20) {
            Toast.makeText(context, "Maximum 20 scanned pages per batch", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val (file, uri) = DocumentScannerHelper.createRawCaptureTarget(context)
            pendingCaptureFile = file
            pendingCaptureUri = uri
            takePictureLauncher.launch(uri)
        } catch (e: Exception) {
            errorMsg = "Camera unavailable on this device: ${e.message}"
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDenied = false
            launchCameraCapture()
        } else {
            permissionDenied = true
        }
    }

    fun requestCameraAndCapture() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            permissionDenied = false
            launchCameraCapture()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun updateSelectedPage(
        filterMode: ScanFilterMode? = null,
        rotationDelta: Int = 0,
        cropPercent: Int? = null
    ) {
        val current = selectedPage ?: return
        val nextFilter = filterMode ?: current.filterMode
        val nextRot = (current.rotationDegrees + rotationDelta) % 360
        val nextCrop = (cropPercent ?: current.cropPercent).coerceIn(0, 20)
        isEnhancing = true
        pdfResult = null
        errorMsg = null
        scope.launch {
            DocumentScannerHelper.renderEnhancedPage(
                context = context,
                rawFile = current.rawFile,
                pageId = current.id,
                filterMode = nextFilter,
                rotationDegrees = nextRot,
                cropPercent = nextCrop,
                previousEnhancedFile = current.enhancedFile
            ).onSuccess { (enhFile, enhUri) ->
                val updated = current.copy(
                    enhancedFile = enhFile,
                    enhancedUri = enhUri,
                    filterMode = nextFilter,
                    rotationDegrees = nextRot,
                    cropPercent = nextCrop
                )
                pages = pages.map { if (it.id == current.id) updated else it }
            }.onFailure { err ->
                errorMsg = err.message ?: "Enhancement failed"
            }
            isEnhancing = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CameraAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Document Scanner",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close scanner")
                }
            }
            Text(
                text = "Capture deed, PAN, or Aadhaar pages clearly. Enhance contrast, rotate, trim margins, then extract with AI or save a small PDF (< 1 MB).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (permissionDenied) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Camera permission is needed to scan document pages. Tap Capture Page again to allow access, or use Photos / PDF upload.",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (errorMsg != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMsg.orEmpty(),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Capture button
            Button(
                onClick = { requestCameraAndCapture() },
                enabled = !isEnhancing && !isBuildingPdf,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("scanner_capture_button")
            ) {
                Icon(Icons.Filled.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (pages.isEmpty()) "Capture Page" else "Capture Next Page (${pages.size}/20)",
                    maxLines = 1
                )
            }

            // Preview area
            if (selectedPage != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = previewBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Scanned page ${selectedIndex + 1} preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp)
                        )
                    }
                    if (isEnhancing) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .padding(12.dp)
                                    .size(28.dp),
                                strokeWidth = 3.dp
                            )
                        }
                    }
                }

                // Multi-page thumbnail strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    pages.forEachIndexed { idx, p ->
                        val isSelected = idx == selectedIndex
                        val thumb = thumbs["${p.id}_${p.enhancedFile.name}"]
                        Box(
                            modifier = Modifier
                                .size(width = 62.dp, height = 78.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable { selectedIndex = idx },
                            contentAlignment = Alignment.Center
                        ) {
                            if (thumb != null) {
                                Image(
                                    bitmap = thumb.asImageBitmap(),
                                    contentDescription = "Page ${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text("P${idx + 1}", style = MaterialTheme.typography.labelSmall)
                            }
                            Surface(
                                shape = RoundedCornerShape(topEnd = 6.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
                                modifier = Modifier.align(Alignment.BottomStart)
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }

                // Filters + Rotate + Delete
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ScanFilterMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedPage.filterMode == mode,
                            onClick = { updateSelectedPage(filterMode = mode) },
                            label = { Text(mode.label, maxLines = 1, softWrap = false) }
                        )
                    }
                    OutlinedButton(
                        onClick = { updateSelectedPage(rotationDelta = 90) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.height(38.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "Rotate 90 degrees", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Rotate", maxLines = 1, softWrap = false)
                    }
                    IconButton(
                        onClick = {
                            val removed = selectedPage
                            DocumentScannerHelper.deleteSafely(removed.rawFile)
                            DocumentScannerHelper.deleteSafely(removed.enhancedFile)
                            val remaining = pages.filterIndexed { i, _ -> i != selectedIndex }
                            pages = remaining
                            selectedIndex = (selectedIndex - 1).coerceAtLeast(0)
                            pdfResult = null
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Remove scanned page",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }

                // Trim edges slider
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Trim Outer Margins",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = "${selectedPage.cropPercent}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    var sliderVal by remember(selectedPage.id, selectedPage.cropPercent) {
                        mutableStateOf(selectedPage.cropPercent.toFloat())
                    }
                    Slider(
                        value = sliderVal,
                        onValueChange = { sliderVal = it },
                        onValueChangeFinished = {
                            updateSelectedPage(cropPercent = sliderVal.roundToInt())
                        },
                        valueRange = 0f..18f,
                        steps = 5
                    )
                }

                // Primary output actions: Scan with AI vs Save Small PDF
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            val aiUris = pages.take(6).map { it.enhancedUri }
                            onDismiss()
                            onScanWithAi(aiUris)
                        },
                        enabled = !isEnhancing && !isBuildingPdf,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("scanner_extract_ai_button")
                    ) {
                        Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (pages.size > 6) "AI (1–6)" else "Scan with AI",
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            isBuildingPdf = true
                            errorMsg = null
                            pdfResult = null
                            scope.launch {
                                val res = PdfToolHelper.photosToCompressedPdf(
                                    context = context,
                                    imageUris = pages.map { it.enhancedUri },
                                    preset = PdfSizePreset.UNDER_1_MB
                                )
                                isBuildingPdf = false
                                res.onSuccess { pdfResult = it }
                                    .onFailure { errorMsg = it.message ?: "Could not create PDF" }
                            }
                        },
                        enabled = !isEnhancing && !isBuildingPdf,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("scanner_build_pdf_button")
                    ) {
                        if (isBuildingPdf) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Small PDF", maxLines = 1, softWrap = false)
                    }
                }

                val res = pdfResult
                if (res != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = EmeraldSuccessContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldSuccess)
                                Text(
                                    text = "Ready: ${res.pageCount} page(s) • ${PdfToolHelper.formatFileSize(res.compressedBytes)}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = EmeraldSuccess
                                )
                            }
                            Button(
                                onClick = { savePdfLauncher.launch(res.suggestedName) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("scanner_save_pdf_button")
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save PDF to Downloads")
                            }
                        }
                    }
                }
            }
        }
    }
}
