package com.armanmaurya.archiv.feature.viewer.pdf

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filter
import kotlin.math.roundToInt

@OptIn(FlowPreview::class)
@Composable
fun PdfPageItem(
    pageIndex: Int,
    pdfViewModel: PdfViewerViewModel,
    scale: Float,
    isFlinging: Boolean,
    viewportWidthPx: Int,
    viewportHeightPx: Int
) {
    val context = LocalContext.current
    val thumbnailBitmapState = remember { mutableStateOf<Bitmap?>(null) }
    val baseBitmapState = remember { mutableStateOf<Bitmap?>(null) }
    val tileBitmapState = remember { mutableStateOf<Bitmap?>(null) }
    val tileRectState = remember { mutableStateOf<RectF?>(null) }

    var pageBoundsInWindow by remember { mutableStateOf(Rect.Zero) }

    LaunchedEffect(pageIndex, pdfViewModel.isLoaded) {
        if (!pdfViewModel.isLoaded) return@LaunchedEffect
        thumbnailBitmapState.value = pdfViewModel.renderPage(pageIndex, 200)
        pdfViewModel.requestTextExtraction(pageIndex)
    }

    LaunchedEffect(pageIndex, pdfViewModel.isLoaded) {
        if (!pdfViewModel.isLoaded) return@LaunchedEffect
        delay(150)
        baseBitmapState.value = pdfViewModel.renderPage(pageIndex, context.resources.displayMetrics.widthPixels)
    }

    LaunchedEffect(pageIndex, scale, isFlinging, pdfViewModel.isLoaded) {
        snapshotFlow { pageBoundsInWindow }
            .filter { pdfViewModel.isLoaded && scale > 1.05f }
            .debounce(if (isFlinging) 400 else 150)
            .collectLatest { bounds ->
                val windowRect = Rect(0f, 0f, viewportWidthPx.toFloat(), viewportHeightPx.toFloat())
                val intersection = windowRect.intersect(bounds)
                if (intersection.isEmpty || intersection.width < 10 || intersection.height < 10) return@collectLatest

                val localX = (intersection.left - bounds.left) / bounds.width
                val localY = (intersection.top - bounds.top) / bounds.height
                val localWidth = intersection.width / bounds.width
                val localHeight = intersection.height / bounds.height

                val normalizedRect = RectF(localX, localY, localX + localWidth, localY + localHeight)
                val tile = pdfViewModel.renderTile(
                    index = pageIndex,
                    tileWidth = intersection.width.roundToInt(),
                    tileHeight = intersection.height.roundToInt(),
                    normalizedRect = normalizedRect
                )

                if (tile != null) {
                    tileBitmapState.value = tile
                    tileRectState.value = normalizedRect
                }
            }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { layoutCoordinates ->
                val pos = layoutCoordinates.positionInWindow()
                val size = layoutCoordinates.size
                pageBoundsInWindow = Rect(pos.x, pos.y, pos.x + size.width, pos.y + size.height)
            }
    ) {
        val thumb = thumbnailBitmapState.value
        val base = baseBitmapState.value

        if (thumb != null) {
            val aspectRatio = thumb.width.toFloat() / thumb.height.toFloat()
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspectRatio)
            ) {
                val currentBase = base ?: thumb
                drawImage(
                    image = currentBase.asImageBitmap(),
                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                    filterQuality = if (base != null) FilterQuality.Medium else FilterQuality.Low
                )

                val tile = tileBitmapState.value
                val normRect = tileRectState.value
                if (tile != null && normRect != null) {
                    val left = normRect.left * size.width
                    val top = normRect.top * size.height
                    val width = normRect.width() * size.width
                    val height = normRect.height() * size.height
                    drawImage(
                        image = tile.asImageBitmap(),
                        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                        dstSize = IntSize(width.roundToInt(), height.roundToInt()),
                        filterQuality = FilterQuality.Medium
                    )
                }

                val activeSelection = pdfViewModel.activeSelection
                if (activeSelection != null && pageIndex in activeSelection.startPageIndex..activeSelection.endPageIndex) {
                    val pageText = pdfViewModel.pageTextCache[pageIndex]
                    val pageSize = pdfViewModel.pageSizes[pageIndex]
                    if (pageText != null && pageSize != null && pageSize.width > 0 && pageSize.height > 0) {
                        val ratioX = size.width / pageSize.width.toFloat()
                        val ratioY = size.height / pageSize.height.toFloat()

                        val start = (if (pageIndex == activeSelection.startPageIndex) activeSelection.startIndex else 0)
                            .coerceIn(pageText.characters.indices)
                        val end = (if (pageIndex == activeSelection.endPageIndex) activeSelection.endIndex else pageText.characters.lastIndex)
                            .coerceIn(pageText.characters.indices)
                        val selectedChars = if (start <= end) pageText.characters.subList(start, end + 1) else emptyList()

                        val lineBoundsMap = mutableMapOf<TextCharacter, TextBounds>()
                        val lineRectList = mutableListOf<TextBounds>()
                        val lines = groupCharactersIntoLines(selectedChars)

                        for (line in lines) {
                            val minX = line.minOf { it.boundingBox.left }
                            val maxX = line.maxOf { it.boundingBox.right }
                            val minY = line.minOf { it.boundingBox.top }
                            val maxY = line.maxOf { it.boundingBox.bottom }
                            val paddingY = (maxY - minY) * 0.35f
                            val rect = TextBounds(minX, minY - paddingY, maxX, maxY + paddingY)
                            lineRectList.add(rect)
                            line.forEach { lineBoundsMap[it] = rect }
                        }

                        val highlightColor = Color(0xFF0066CC).copy(alpha = 0.3f)
                        for (rect in lineRectList) {
                            drawRect(
                                color = highlightColor,
                                topLeft = Offset(rect.left * ratioX, rect.top * ratioY),
                                size = Size(rect.width * ratioX, rect.height * ratioY)
                            )
                        }

                        val handleColor = Color(0xFF0066CC)
                        if (pageIndex == activeSelection.startPageIndex) {
                            val startChar = pageText.characters.getOrNull(activeSelection.startIndex)
                            if (startChar != null) {
                                lineBoundsMap[startChar]?.let { lineRect ->
                                    val x = startChar.boundingBox.left * ratioX
                                    drawLine(handleColor, Offset(x, lineRect.top * ratioY), Offset(x, lineRect.bottom * ratioY), 2.dp.toPx())
                                    drawCircle(handleColor, 6.dp.toPx(), Offset(x, lineRect.bottom * ratioY + 6.dp.toPx()))
                                }
                            }
                        }

                        if (pageIndex == activeSelection.endPageIndex) {
                            val endChar = pageText.characters.getOrNull(activeSelection.endIndex)
                            if (endChar != null) {
                                lineBoundsMap[endChar]?.let { lineRect ->
                                    val x = endChar.boundingBox.right * ratioX
                                    drawLine(handleColor, Offset(x, lineRect.top * ratioY), Offset(x, lineRect.bottom * ratioY), 2.dp.toPx())
                                    drawCircle(handleColor, 6.dp.toPx(), Offset(x, lineRect.bottom * ratioY + 6.dp.toPx()))
                                }
                            }
                        }
                    }
                }

                if (pdfViewModel.isSearchActive && pdfViewModel.searchQuery.isNotEmpty()) {
                    val pageText = pdfViewModel.pageTextCache[pageIndex]
                    val pageSize = pdfViewModel.pageSizes[pageIndex]
                    if (pageText != null && pageSize != null && pageSize.width > 0 && pageSize.height > 0) {
                        val ratioX = size.width / pageSize.width.toFloat()
                        val ratioY = size.height / pageSize.height.toFloat()

                        val results = pdfViewModel.searchResults.filter { it.pageIndex == pageIndex }
                        results.forEach { result ->
                            val isActive = pdfViewModel.searchResults.getOrNull(pdfViewModel.currentSearchIndex) == result
                            val highlightColor = if (isActive) {
                                Color(0xFFFF9800).copy(alpha = 0.5f)
                            } else {
                                Color(0xFFFFFF00).copy(alpha = 0.4f)
                            }

                            val startIndex = result.startIndex.coerceIn(pageText.characters.indices)
                            val endIndex = result.endIndex.coerceIn(pageText.characters.indices)
                            val matchingChars = pageText.characters.subList(startIndex, endIndex + 1)

                            for (line in groupCharactersIntoLines(matchingChars)) {
                                val minX = line.minOf { it.boundingBox.left }
                                val maxX = line.maxOf { it.boundingBox.right }
                                val minY = line.minOf { it.boundingBox.top }
                                val maxY = line.maxOf { it.boundingBox.bottom }
                                val paddingY = (maxY - minY) * 0.35f

                                drawRect(
                                    color = highlightColor,
                                    topLeft = Offset(minX * ratioX, (minY - paddingY) * ratioY),
                                    size = Size((maxX - minX) * ratioX, (maxY - minY + 2 * paddingY) * ratioY)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f / 1.414f)
                    .background(Color.LightGray)
            )
        }
    }
}
