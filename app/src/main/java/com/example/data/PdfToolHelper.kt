package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

enum class PdfSizePreset(val label: String, val targetBytes: Long, val defaultMaxDim: Int, val defaultQuality: Int) {
    UNDER_500_KB("Under 500 KB", 480L * 1024L, 1240, 62),
    UNDER_1_MB("Under 1 MB", 960L * 1024L, 1500, 72),
    UNDER_2_MB("Under 2 MB", 1900L * 1024L, 1754, 80),
    BALANCED("Clear / High", 4500L * 1024L, 2000, 86)
}

data class PdfBuildResult(
    val outputFile: File,
    val suggestedName: String,
    val pageCount: Int,
    val originalBytes: Long,
    val compressedBytes: Long
)

object PdfToolHelper {

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val kb = bytes / 1024.0
        return if (kb >= 1024.0) {
            String.format("%.2f MB", kb / 1024.0)
        } else {
            String.format("%.0f KB", kb)
        }
    }

    private fun querySize(context: Context, uri: Uri): Long {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getLong(0) else 0L
            } ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) ?: "" else ""
            } ?: ""
        } catch (_: Exception) {
            ""
        }
    }

    private fun readExifRotation(context: Context, uri: Uri): Int {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        } catch (_: Exception) {
            0
        }
    }

    private fun decodeSampledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val origW = bounds.outWidth
        val origH = bounds.outHeight
        if (origW <= 0 || origH <= 0) return null

        var sample = 1
        while ((origW / sample) > maxDim * 1.6 || (origH / sample) > maxDim * 1.6) {
            sample *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val rotation = readExifRotation(context, uri)
        val rotated = if (rotation != 0) {
            val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
            val r = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            if (r !== decoded) decoded.recycle()
            r
        } else {
            decoded
        }

        return scaleDownTo(rotated, maxDim)
    }

    private fun scaleDownTo(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width
        val h = src.height
        val longest = max(w, h)
        if (longest <= maxDim) return src
        val ratio = maxDim.toFloat() / longest.toFloat()
        val targetW = (w * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (h * ratio).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(src, targetW, targetH, true)
        if (scaled !== src) src.recycle()
        return scaled
    }

    private fun recompressBitmap(src: Bitmap, maxDim: Int, jpegQuality: Int): Bitmap {
        val sized = if (max(src.width, src.height) > maxDim) {
            val ratio = maxDim.toFloat() / max(src.width, src.height).toFloat()
            Bitmap.createScaledBitmap(
                src,
                (src.width * ratio).roundToInt().coerceAtLeast(1),
                (src.height * ratio).roundToInt().coerceAtLeast(1),
                true
            )
        } else {
            src
        }
        val baos = ByteArrayOutputStream()
        sized.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(28, 92), baos)
        if (sized !== src) sized.recycle()
        val bytes = baos.toByteArray()
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: src
    }

    private fun writePagesToPdf(pages: List<Bitmap>, maxDim: Int, quality: Int, outFile: File) {
        val doc = PdfDocument()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        try {
            pages.forEachIndexed { idx, rawPage ->
                val jpegPage = recompressBitmap(rawPage, maxDim, quality)
                val info = PdfDocument.PageInfo.Builder(jpegPage.width, jpegPage.height, idx + 1).create()
                val page = doc.startPage(info)
                val canvas: Canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                canvas.drawBitmap(jpegPage, 0f, 0f, paint)
                doc.finishPage(page)
                if (jpegPage !== rawPage) jpegPage.recycle()
            }
            FileOutputStream(outFile).use { fos ->
                doc.writeTo(fos)
            }
        } finally {
            doc.close()
        }
    }

    private fun renderCompressedPdfFromBitmaps(
        context: Context,
        pages: List<Bitmap>,
        preset: PdfSizePreset,
        originalBytes: Long,
        suggestedName: String
    ): PdfBuildResult {
        val outFile = File(context.cacheDir, "deedfill_compressed_${System.currentTimeMillis()}.pdf")
        // Adaptive multi-pass compression to hit Bihar Bhumi target size cleanly
        val attempts = listOf(
            preset.defaultMaxDim to preset.defaultQuality,
            (preset.defaultMaxDim * 0.85f).roundToInt().coerceAtLeast(960) to (preset.defaultQuality - 14).coerceAtLeast(45),
            (preset.defaultMaxDim * 0.72f).roundToInt().coerceAtLeast(820) to (preset.defaultQuality - 26).coerceAtLeast(36),
            760 to 30
        )

        var chosenSize = Long.MAX_VALUE
        for ((dim, q) in attempts) {
            writePagesToPdf(pages, dim, q, outFile)
            chosenSize = outFile.length()
            if (chosenSize <= preset.targetBytes) break
        }
        return PdfBuildResult(
            outputFile = outFile,
            suggestedName = suggestedName,
            pageCount = pages.size,
            originalBytes = originalBytes,
            compressedBytes = chosenSize
        )
    }

    suspend fun photosToCompressedPdf(
        context: Context,
        imageUris: List<Uri>,
        preset: PdfSizePreset
    ): Result<PdfBuildResult> = withContext(Dispatchers.IO) {
        val bitmaps = mutableListOf<Bitmap>()
        try {
            if (imageUris.isEmpty()) return@withContext Result.failure(IllegalArgumentException("No photos selected"))
            val origBytes = imageUris.sumOf { querySize(context, it) }
            for (uri in imageUris.take(20)) {
                val bmp = decodeSampledBitmap(context, uri, preset.defaultMaxDim)
                if (bmp != null) bitmaps.add(bmp)
            }
            if (bitmaps.isEmpty()) return@withContext Result.failure(IllegalStateException("Could not decode selected photos"))
            val name = "DeedFill_Merged_${preset.name.lowercase()}.pdf"
            Result.success(renderCompressedPdfFromBitmaps(context, bitmaps, preset, origBytes, name))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            bitmaps.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    suspend fun compressExistingPdf(
        context: Context,
        pdfUri: Uri,
        preset: PdfSizePreset
    ): Result<PdfBuildResult> = withContext(Dispatchers.IO) {
        val bitmaps = mutableListOf<Bitmap>()
        try {
            val origBytes = querySize(context, pdfUri)
            val baseName = queryDisplayName(context, pdfUri)
                .removeSuffix(".pdf")
                .removeSuffix(".PDF")
                .ifBlank { "Document" }

            val pfd = context.contentResolver.openFileDescriptor(pdfUri, "r")
                ?: return@withContext Result.failure(IllegalStateException("Could not open PDF file"))

            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    val maxPages = renderer.pageCount.coerceAtMost(25)
                    for (i in 0 until maxPages) {
                        renderer.openPage(i).use { page ->
                            val scale = (preset.defaultMaxDim.toFloat() / max(page.width, page.height).toFloat())
                                .coerceIn(0.8f, 2.5f)
                            val targetW = (page.width * scale).roundToInt().coerceAtLeast(1)
                            val targetH = (page.height * scale).roundToInt().coerceAtLeast(1)
                            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmaps.add(bmp)
                        }
                    }
                }
            }

            if (bitmaps.isEmpty()) return@withContext Result.failure(IllegalStateException("PDF has no readable pages"))
            Result.success(renderCompressedPdfFromBitmaps(context, bitmaps, preset, origBytes, "${baseName}_compressed.pdf"))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            bitmaps.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    suspend fun copyFileToUri(context: Context, source: File, destination: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                context.contentResolver.openOutputStream(destination)?.use { out ->
                    source.inputStream().use { input -> input.copyTo(out) }
                } ?: return@withContext Result.failure(IllegalStateException("Could not write to selected location"))
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
