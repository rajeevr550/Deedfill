package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

enum class ScanFilterMode(val label: String) {
    ORIGINAL("Original"),
    CRISP_COLOR("Crisp"),
    GRAYSCALE("Gray"),
    CLEAN_BW("B&W")
}

data class ScannedPage(
    val id: String,
    val rawUri: Uri,
    val rawFile: File,
    val enhancedUri: Uri,
    val enhancedFile: File,
    val filterMode: ScanFilterMode = ScanFilterMode.CRISP_COLOR,
    val rotationDegrees: Int = 0,
    val cropPercent: Int = 0
)

/**
 * Pure-Android camera document scanner helper using FileProvider cache URIs,
 * EXIF normalization, ColorMatrix document enhancement, rotation, and edge trim.
 * Requires zero broad storage permissions.
 */
object DocumentScannerHelper {

    private const val MAX_PREVIEW_DIM = 1800
    private const val MAX_THUMB_DIM = 360

    fun scansDir(context: Context): File = File(context.cacheDir, "scans").apply { mkdirs() }

    fun createRawCaptureTarget(context: Context): Pair<File, Uri> {
        val stamp = System.currentTimeMillis()
        val file = File(scansDir(context), "scan_raw_${stamp}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return file to uri
    }

    fun createEnhancedFile(context: Context, pageId: String): Pair<File, Uri> {
        val file = File(scansDir(context), "scan_enh_${pageId}_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return file to uri
    }

    suspend fun renderEnhancedPage(
        context: Context,
        rawFile: File,
        pageId: String,
        filterMode: ScanFilterMode,
        rotationDegrees: Int,
        cropPercent: Int,
        previousEnhancedFile: File? = null
    ): Result<Pair<File, Uri>> = withContext(Dispatchers.IO) {
        runCatching {
            val base = decodeBitmapWithExif(rawFile, MAX_PREVIEW_DIM)
            val rotated = if (rotationDegrees % 360 != 0) {
                val matrix = Matrix().apply { postRotate((rotationDegrees % 360).toFloat()) }
                Bitmap.createBitmap(base, 0, 0, base.width, base.height, matrix, true).also {
                    if (it !== base) base.recycle()
                }
            } else {
                base
            }

            val cropped = applyEdgeCrop(rotated, cropPercent).also {
                if (it !== rotated) rotated.recycle()
            }

            val filtered = applyFilter(cropped, filterMode).also {
                if (it !== cropped) cropped.recycle()
            }

            val (outFile, outUri) = createEnhancedFile(context, pageId)
            FileOutputStream(outFile).use { fos ->
                filtered.compress(Bitmap.CompressFormat.JPEG, 88, fos)
            }
            filtered.recycle()

            if (previousEnhancedFile != null && previousEnhancedFile.absolutePath != rawFile.absolutePath) {
                runCatching { previousEnhancedFile.delete() }
            }
            outFile to outUri
        }
    }

    suspend fun decodeThumbnail(file: File): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            if (!file.exists()) return@runCatching null
            decodeBitmapWithExif(file, MAX_THUMB_DIM)
        }.getOrNull()
    }

    fun deleteSafely(file: File?) {
        if (file == null) return
        runCatching {
            if (file.exists()) file.delete()
        }
    }

    private fun decodeBitmapWithExif(file: File, maxDim: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val maxSide = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (maxSide / sample > maxDim) sample *= 2

        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, opts)
            ?: throw IllegalStateException("Could not read captured image")

        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val deg = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (deg == 0f) return decoded
        val matrix = Matrix().apply { postRotate(deg) }
        return Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
            if (it !== decoded) decoded.recycle()
        }
    }

    private fun applyEdgeCrop(source: Bitmap, cropPercent: Int): Bitmap {
        val safePct = cropPercent.coerceIn(0, 20)
        if (safePct == 0) return source
        val insetX = (source.width * safePct / 100f).roundToInt()
        val insetY = (source.height * safePct / 100f).roundToInt()
        val newW = (source.width - insetX * 2).coerceAtLeast(100)
        val newH = (source.height - insetY * 2).coerceAtLeast(100)
        if (newW >= source.width || newH >= source.height) return source
        return Bitmap.createBitmap(source, insetX, insetY, newW, newH)
    }

    private fun applyFilter(source: Bitmap, mode: ScanFilterMode): Bitmap {
        if (mode == ScanFilterMode.ORIGINAL) return source
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val matrix = ColorMatrix()

        when (mode) {
            ScanFilterMode.ORIGINAL -> Unit
            ScanFilterMode.CRISP_COLOR -> {
                val contrast = 1.24f
                val brightness = -12f
                matrix.set(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, brightness,
                        0f, contrast, 0f, 0f, brightness,
                        0f, 0f, contrast, 0f, brightness,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            }
            ScanFilterMode.GRAYSCALE -> {
                val sat = ColorMatrix().apply { setSaturation(0f) }
                val contrast = 1.28f
                val brightness = -14f
                val tone = ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, brightness,
                        0f, contrast, 0f, 0f, brightness,
                        0f, 0f, contrast, 0f, brightness,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                matrix.setConcat(tone, sat)
            }
            ScanFilterMode.CLEAN_BW -> {
                val sat = ColorMatrix().apply { setSaturation(0f) }
                val contrast = 2.65f
                val brightness = -165f
                val threshold = ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, brightness,
                        0f, contrast, 0f, 0f, brightness,
                        0f, 0f, contrast, 0f, brightness,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                matrix.setConcat(threshold, sat)
            }
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(matrix)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return out
    }
}
