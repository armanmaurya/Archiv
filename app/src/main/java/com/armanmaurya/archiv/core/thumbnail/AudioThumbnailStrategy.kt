package com.armanmaurya.archiv.core.thumbnail

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import com.armanmaurya.archiv.core.format.DocumentFormat
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * Extracts embedded album artwork from audio files for library thumbnails.
 */
class AudioThumbnailStrategy(
    private val appContext: Context,
    private val dispatchers: DispatcherProvider
) : ThumbnailStrategy {

    override fun supports(format: DocumentFormat): Boolean = format == DocumentFormat.AUDIO

    override suspend fun generate(request: DocumentThumbnailRequest): Bitmap? = withContext(dispatchers.io) {
        val targetMax = max(request.targetWidthPx, request.targetHeightPx).coerceAtLeast(1)
        val retriever = MediaMetadataRetriever()
        try {
            if (request.filePath.startsWith("content://") || request.filePath.startsWith("file://")) {
                retriever.setDataSource(appContext, Uri.parse(request.filePath))
            } else {
                retriever.setDataSource(request.filePath)
            }
            val artBytes = retriever.embeddedPicture ?: return@withContext null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(artBytes, 0, artBytes.size, bounds)
            val largest = max(bounds.outWidth, bounds.outHeight)
            var sample = 1
            while (largest / (sample * 2) >= targetMax * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeByteArray(artBytes, 0, artBytes.size, opts)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }
}
