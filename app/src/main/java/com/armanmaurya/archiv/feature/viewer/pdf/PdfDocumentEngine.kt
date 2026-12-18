package com.armanmaurya.archiv.feature.viewer.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.ui.unit.IntSize
import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionURI
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

private class TextPositionStripper : PDFTextStripper() {
    val characters = mutableListOf<TextCharacter>()

    override fun writeString(string: String?, textPositions: MutableList<TextPosition>?) {
        textPositions?.forEach { pos ->
            val rect = TextBounds(
                pos.xDirAdj,
                pos.yDirAdj - pos.heightDir,
                pos.xDirAdj + pos.widthDirAdj,
                pos.yDirAdj
            )
            characters.add(TextCharacter(pos.unicode, rect))
        }
    }
}

data class OpenedPdfInfo(
    val pageCount: Int,
    val fileSizeBytes: Long
)

/**
 * Encapsulates low-level PDF rendering ([PdfRenderer]) and text/annotation extraction ([PDDocument])
 * behind a thread-safe, disposable engine so ViewModels stay focused on UI state.
 */
class PdfDocumentEngine(
    private val appContext: Context,
    private val dispatchers: DispatcherProvider
) {
    private var renderer: PdfRenderer? = null
    private var fileDescriptor: ParcelFileDescriptor? = null
    @Volatile
    private var pdDocument: PDDocument? = null
    private var tempPdfFile: File? = null
    private val rendererMutex = Mutex()
    @Volatile
    private var isClosed = false

    suspend fun open(uri: Uri): OpenedPdfInfo = withContext(dispatchers.io) {
        PDFBoxResourceLoader.init(appContext)
        val tempFile = File(appContext.cacheDir, "temp_viewer_${System.currentTimeMillis()}.pdf")
        appContext.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(tempFile).use { output ->
                input.copyTo(output)
            }
        } ?: throw IOException("Unable to open PDF stream.")

        tempPdfFile = tempFile
        val fileSize = tempFile.length()

        val pfd = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
        fileDescriptor = pfd
        val newRenderer = PdfRenderer(pfd)
        renderer = newRenderer

        OpenedPdfInfo(
            pageCount = newRenderer.pageCount,
            fileSizeBytes = fileSize
        )
    }

    suspend fun loadTextDocument() = withContext(dispatchers.io) {
        val file = tempPdfFile ?: return@withContext
        runCatching {
            pdDocument = PDDocument.load(file)
        }
    }

    suspend fun readPageSize(index: Int): IntSize? = withContext(dispatchers.io) {
        rendererMutex.withLock {
            runCatching {
                renderer?.openPage(index)?.use { page ->
                    IntSize(page.width, page.height)
                }
            }.getOrNull()
        }
    }

    suspend fun renderPage(index: Int, pageCount: Int, targetWidth: Int = 0): Bitmap? =
        withContext(dispatchers.io) {
            if (index < 0 || index >= pageCount) return@withContext null

            rendererMutex.withLock {
                val currentRenderer = renderer ?: return@withLock null
                runCatching {
                    currentRenderer.openPage(index).use { page ->
                        val width: Int
                        val height: Int
                        if (targetWidth > 0) {
                            val aspectRatio = page.width.toFloat() / page.height.toFloat()
                            width = targetWidth
                            height = (targetWidth / aspectRatio).toInt().coerceAtLeast(1)
                        } else {
                            width = page.width
                            height = page.height
                        }

                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }.getOrNull()
            }
        }

    suspend fun renderTile(
        index: Int,
        pageCount: Int,
        tileWidth: Int,
        tileHeight: Int,
        normalizedRect: RectF
    ): Bitmap? = withContext(dispatchers.io) {
        if (index < 0 || index >= pageCount || tileWidth <= 0 || tileHeight <= 0) {
            return@withContext null
        }

        rendererMutex.withLock {
            val currentRenderer = renderer ?: return@withLock null
            runCatching {
                currentRenderer.openPage(index).use { page ->
                    val bitmap = Bitmap.createBitmap(tileWidth, tileHeight, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.WHITE)
                    val matrix = Matrix()
                    val scaleX = tileWidth / (normalizedRect.width() * page.width)
                    val scaleY = tileHeight / (normalizedRect.height() * page.height)
                    matrix.postScale(scaleX, scaleY)
                    matrix.postTranslate(
                        -normalizedRect.left * page.width * scaleX,
                        -normalizedRect.top * page.height * scaleY
                    )
                    page.render(bitmap, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap
                }
            }.getOrNull()
        }
    }

    suspend fun extractPageTextAndLinks(index: Int): Pair<PageText?, PageLinks?> =
        withContext(dispatchers.default) {
            var attempts = 0
            while (pdDocument == null && attempts < 50 && !isClosed) {
                delay(100)
                attempts++
            }
            val doc = pdDocument ?: return@withContext (null to null)
            if (index < 0 || index >= doc.numberOfPages) return@withContext (null to null)

            val pageText = runCatching {
                val stripper = TextPositionStripper().apply {
                    startPage = index + 1
                    endPage = index + 1
                }
                stripper.getText(doc)
                PageText(stripper.characters)
            }.getOrNull()

            val pageLinks = runCatching {
                val page = doc.getPage(index)
                val links = mutableListOf<PdfLink>()
                val pageHeight = page.mediaBox.height
                for (annotation in page.annotations) {
                    if (annotation is PDAnnotationLink) {
                        val action = annotation.action
                        if (action is PDActionURI) {
                            val rect = annotation.rectangle
                            links.add(
                                PdfLink(
                                    uri = action.uri,
                                    boundingBox = TextBounds(
                                        rect.lowerLeftX,
                                        pageHeight - rect.upperRightY,
                                        rect.upperRightX,
                                        pageHeight - rect.lowerLeftY
                                    )
                                )
                            )
                        }
                    }
                }
                PageLinks(links)
            }.getOrNull()

            pageText to pageLinks
        }

    fun close() {
        isClosed = true
        runCatching { renderer?.close() }
        runCatching { fileDescriptor?.close() }
        runCatching { pdDocument?.close() }
        runCatching { tempPdfFile?.delete() }
        renderer = null
        fileDescriptor = null
        pdDocument = null
        tempPdfFile = null
    }
}
