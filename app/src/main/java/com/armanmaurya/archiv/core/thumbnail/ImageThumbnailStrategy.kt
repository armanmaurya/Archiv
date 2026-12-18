package com.armanmaurya.archiv.core.thumbnail

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import com.armanmaurya.archiv.core.format.DocumentFormat
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/**
 * Generates sampled, EXIF-oriented thumbnails for image documents.
 */
class ImageThumbnailStrategy(
    private val appContext: Context,
    private val dispatchers: DispatcherProvider
) : ThumbnailStrategy {

    override fun supports(format: DocumentFormat): Boolean = format == DocumentFormat.IMAGE

    override suspend fun generate(request: DocumentThumbnailRequest): Bitmap? = withContext(dispatchers.io) {
        val targetWidth = request.targetWidthPx
        val targetHeight = request.targetHeightPx
        if (targetWidth <= 0 || targetHeight <= 0) return@withContext null

        val maxDim = max(targetWidth, targetHeight) * 2
        val rawBitmap = decodeSampled(request.filePath, maxDim) ?: return@withContext null
        val rotationDegrees = readExifRotation(request.filePath)
        if (rotationDegrees == 0f) {
            rawBitmap
        } else {
            val matrix = Matrix().apply { postRotate(rotationDegrees) }
            runCatching {
                Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
                    .also { rotated ->
                        if (rotated !== rawBitmap && !rawBitmap.isRecycled) rawBitmap.recycle()
                    }
            }.getOrDefault(rawBitmap)
        }
    }

    private fun decodeSampled(filePath: String, maxDimension: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (filePath.startsWith("content://") || filePath.startsWith("file://")) {
                val uri = Uri.parse(filePath)
                appContext.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                val sample = calculateSampleSize(max(bounds.outWidth, bounds.outHeight), maxDimension)
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                appContext.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            } else {
                val file = File(filePath)
                if (!file.exists() || !file.isFile) return null
                BitmapFactory.decodeFile(filePath, bounds)
                val sample = calculateSampleSize(max(bounds.outWidth, bounds.outHeight), maxDimension)
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                BitmapFactory.decodeFile(filePath, opts)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun readExifRotation(filePath: String): Float {
        return try {
            val exif = if (filePath.startsWith("content://") || filePath.startsWith("file://")) {
                appContext.contentResolver.openInputStream(Uri.parse(filePath))?.use { ExifInterface(it) }
            } else {
                ExifInterface(filePath)
            } ?: return 0f

            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } catch (_: Exception) {
            0f
        }
    }

    private fun calculateSampleSize(largestDimension: Int, maxDimension: Int): Int {
        if (largestDimension <= maxDimension) return 1
        var sample = 1
        while (largestDimension / (sample * 2) >= maxDimension) {
            sample *= 2
        }
        return sample
    }
}
