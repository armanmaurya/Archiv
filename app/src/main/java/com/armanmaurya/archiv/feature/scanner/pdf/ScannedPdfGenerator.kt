package com.armanmaurya.archiv.feature.scanner.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfDocument
import com.armanmaurya.archiv.bitmap.applyBitmapFilter
import com.armanmaurya.archiv.bitmap.decodeSampledBitmap
import com.armanmaurya.archiv.bitmap.rotateBitmapQuarterTurns
import com.armanmaurya.archiv.bitmap.warpBitmapWithQuad
import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import com.armanmaurya.archiv.feature.scanner.PageState
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException

/**
 * Converts a sequence of edited scanner [PageState] entries into a multi-page PDF byte payload.
 */
class ScannedPdfGenerator(
    private val appContext: Context,
    private val dispatchers: DispatcherProvider
) {
    suspend fun generatePdf(pages: List<PageState>): ByteArray = withContext(dispatchers.io) {
        if (pages.isEmpty()) {
            throw IOException("Capture at least one page before saving.")
        }

        val pdfDocument = PdfDocument()
        try {
            pages.forEachIndexed { index, pageState ->
                val bitmap = renderPage(pageState)
                val page = pdfDocument.startPage(
                    PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, index + 1).create()
                )
                try {
                    page.canvas.drawBitmap(bitmap, 0f, 0f, null)
                } finally {
                    pdfDocument.finishPage(page)
                    bitmap.recycle()
                }
            }
            val outputStream = ByteArrayOutputStream()
            pdfDocument.writeTo(outputStream)
            val bytes = outputStream.toByteArray()
            if (bytes.isEmpty()) {
                throw IOException("Generated PDF is empty.")
            }
            bytes
        } finally {
            pdfDocument.close()
        }
    }

    private fun renderPage(pageState: PageState): Bitmap {
        val decodedBitmap = decodeSampledBitmap(appContext, pageState.uri)
            ?: throw IOException("Unable to decode captured page: ${pageState.uri}")
        var rotatedBitmap = decodedBitmap
        var filteredBitmap = decodedBitmap
        var warpedBitmap: Bitmap? = null
        var outputBitmap: Bitmap? = null

        try {
            val normalizedRotation = ((pageState.rotation % 4) + 4) % 4
            rotatedBitmap = rotateBitmapQuarterTurns(decodedBitmap, normalizedRotation)
            filteredBitmap = applyBitmapFilter(rotatedBitmap, pageState.filter)
            warpedBitmap = warpBitmapWithQuad(filteredBitmap, pageState.cropBounds)
            outputBitmap = warpedBitmap ?: filteredBitmap
            return outputBitmap
        } finally {
            if (decodedBitmap !== outputBitmap && !decodedBitmap.isRecycled) {
                decodedBitmap.recycle()
            }
            if (rotatedBitmap !== decodedBitmap && rotatedBitmap !== outputBitmap && !rotatedBitmap.isRecycled) {
                rotatedBitmap.recycle()
            }
            if (filteredBitmap !== rotatedBitmap && filteredBitmap !== outputBitmap && !filteredBitmap.isRecycled) {
                filteredBitmap.recycle()
            }
            if (warpedBitmap != null && warpedBitmap !== outputBitmap && !warpedBitmap.isRecycled) {
                warpedBitmap.recycle()
            }
        }
    }
}
