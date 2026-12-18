package com.armanmaurya.archiv.core.thumbnail

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import com.armanmaurya.archiv.core.format.DocumentFormat
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * Renders the first page of a PDF document into a thumbnail bitmap using [PdfRenderer].
 */
class PdfThumbnailStrategy(
    private val appContext: Context,
    private val dispatchers: DispatcherProvider
) : ThumbnailStrategy {

    override fun supports(format: DocumentFormat): Boolean = format == DocumentFormat.PDF

    override suspend fun generate(request: DocumentThumbnailRequest): Bitmap? = withContext(dispatchers.io) {
        val targetWidthPx = request.targetWidthPx
        val targetHeightPx = request.targetHeightPx
        if (targetWidthPx <= 0 || targetHeightPx <= 0) return@withContext null

        val fileDescriptor = openDescriptor(request.filePath) ?: return@withContext null
        try {
            val renderer = PdfRenderer(fileDescriptor)
            try {
                if (renderer.pageCount <= 0) return@withContext null
                val page = renderer.openPage(0)
                try {
                    val pageWidth = page.width.coerceAtLeast(1)
                    val pageHeight = page.height.coerceAtLeast(1)
                    val scale = minOf(
                        targetWidthPx.toFloat() / pageWidth.toFloat(),
                        targetHeightPx.toFloat() / pageHeight.toFloat()
                    )
                    val bitmapWidth = (pageWidth * scale).toInt().coerceAtLeast(1)
                    val bitmapHeight = (pageHeight * scale).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(bitmapWidth, bitmapHeight, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(0xFFFFFFFF.toInt())
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap
                } finally {
                    page.close()
                }
            } finally {
                renderer.close()
            }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalStateException) {
            null
        } finally {
            runCatching { fileDescriptor.close() }
        }
    }

    private fun openDescriptor(filePath: String): ParcelFileDescriptor? {
        return try {
            if (filePath.startsWith("content://") || filePath.startsWith("file://")) {
                appContext.contentResolver.openFileDescriptor(Uri.parse(filePath), "r")
            } else {
                val file = File(filePath)
                if (!file.exists() || !file.isFile) return null
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }
}
