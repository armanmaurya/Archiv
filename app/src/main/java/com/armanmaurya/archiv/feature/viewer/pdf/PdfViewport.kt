package com.armanmaurya.archiv.feature.viewer.pdf

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.animate
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun PdfViewport(
    pdfViewModel: PdfViewerViewModel,
    zoomPanState: PdfZoomPanState,
    screenWidth: Dp,
    screenWidthPx: Int,
    screenHeightPx: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val viewConfiguration = LocalViewConfiguration.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()

    val velocityTracker = remember { VelocityTracker() }
    val flingJob = remember { mutableStateOf<Job?>(null) }
    val splineDecay = rememberSplineBasedDecay<Float>()
    var isFlinging by remember { mutableStateOf(false) }

    fun getLinkAtPosition(screenX: Float, screenY: Float): PdfLink? {
        val touchX = screenX + zoomPanState.horizontalState.value
        val touchY = screenY - zoomPanState.listPositionInWindow.y

        for (item in zoomPanState.listState.layoutInfo.visibleItemsInfo) {
            val itemTop = item.offset
            val itemBottom = item.offset + item.size
            if (touchY in itemTop.toFloat()..itemBottom.toFloat()) {
                val localY = touchY - itemTop
                val pageIndex = item.index
                val pageSize = pdfViewModel.pageSizes[pageIndex] ?: continue
                if (pageSize.width > 0 && pageSize.height > 0) {
                    val renderedWidth = screenWidthPx * zoomPanState.scale
                    val pdfX = touchX * (pageSize.width.toFloat() / renderedWidth)
                    val pdfY = localY * (pageSize.height.toFloat() / item.size.toFloat())

                    val pageLinks = pdfViewModel.pageLinksCache[pageIndex] ?: continue
                    for (link in pageLinks.links) {
                        val rect = link.boundingBox
                        if (pdfX in rect.left..rect.right && pdfY in rect.top..rect.bottom) {
                            return link
                        }
                    }
                }
            }
        }
        return null
    }

    fun getCharacterAtPosition(screenX: Float, screenY: Float): Pair<Int, Int>? {
        val touchX = screenX + zoomPanState.horizontalState.value
        val touchY = screenY - zoomPanState.listPositionInWindow.y

        for (item in zoomPanState.listState.layoutInfo.visibleItemsInfo) {
            val itemTop = item.offset
            val itemBottom = item.offset + item.size
            if (touchY in itemTop.toFloat()..itemBottom.toFloat()) {
                val localY = touchY - itemTop
                val pageIndex = item.index
                val pageSize = pdfViewModel.pageSizes[pageIndex] ?: continue
                if (pageSize.width > 0 && pageSize.height > 0) {
                    val renderedWidth = screenWidthPx * zoomPanState.scale
                    val ratioX = pageSize.width.toFloat() / renderedWidth
                    val ratioY = pageSize.height.toFloat() / item.size.toFloat()
                    val pdfX = touchX * ratioX
                    val pdfY = localY * ratioY

                    val pageText = pdfViewModel.pageTextCache[pageIndex] ?: continue
                    val paddingX = 15f * ratioX
                    val paddingY = 20f * ratioY
                    for ((charIndex, char) in pageText.characters.withIndex()) {
                        val rect = char.boundingBox
                        if (pdfX >= rect.left - paddingX && pdfX <= rect.right + paddingX &&
                            pdfY >= rect.top - paddingY && pdfY <= rect.bottom + paddingY
                        ) {
                            return pageIndex to charIndex
                        }
                    }
                }
            }
        }
        return null
    }

    fun getHandleAtPosition(screenX: Float, screenY: Float): DragHandle {
        val sel = pdfViewModel.activeSelection ?: return DragHandle.NONE
        val touchX = screenX + zoomPanState.horizontalState.value
        val touchY = screenY - zoomPanState.listPositionInWindow.y

        for (item in zoomPanState.listState.layoutInfo.visibleItemsInfo) {
            if (item.index != sel.startPageIndex && item.index != sel.endPageIndex) continue
            val itemTop = item.offset
            if (touchY >= itemTop && touchY <= itemTop + item.size) {
                val localY = touchY - itemTop
                val pageSize = pdfViewModel.pageSizes[item.index] ?: continue
                if (pageSize.width > 0 && pageSize.height > 0) {
                    val renderedWidth = screenWidthPx * zoomPanState.scale
                    val ratioX = pageSize.width.toFloat() / renderedWidth
                    val ratioY = pageSize.height.toFloat() / item.size.toFloat()
                    val pdfX = touchX * ratioX
                    val pdfY = localY * ratioY

                    val pageText = pdfViewModel.pageTextCache[item.index] ?: continue
                    val hitPaddingX = with(density) { 32.dp.toPx() } * ratioX
                    val hitPaddingY = with(density) { 32.dp.toPx() } * ratioY

                    if (item.index == sel.startPageIndex) {
                        pageText.characters.getOrNull(sel.startIndex)?.boundingBox?.let { rect ->
                            if (abs(pdfX - rect.left) < hitPaddingX && abs(pdfY - rect.bottom) < hitPaddingY * 1.5f) {
                                return DragHandle.LEFT
                            }
                        }
                    }
                    if (item.index == sel.endPageIndex) {
                        pageText.characters.getOrNull(sel.endIndex)?.boundingBox?.let { rect ->
                            if (abs(pdfX - rect.right) < hitPaddingX && abs(pdfY - rect.bottom) < hitPaddingY * 1.5f) {
                                return DragHandle.RIGHT
                            }
                        }
                    }
                }
            }
        }
        return DragHandle.NONE
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { offset ->
                        val link = getLinkAtPosition(offset.x, offset.y)
                        if (link != null) {
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.uri)))
                            } catch (_: Exception) {
                                Toast.makeText(context, "Could not open link", Toast.LENGTH_SHORT).show()
                            }
                        } else if (pdfViewModel.activeSelection != null) {
                            pdfViewModel.clearSelection()
                        } else {
                            pdfViewModel.toggleTopBar()
                        }
                    },
                    onDoubleTap = { centroid ->
                        flingJob.value?.cancel()
                        coroutineScope.launch {
                            if (abs(zoomPanState.scale - 1f) > 0.05f) {
                                zoomPanState.reset()
                            } else {
                                val startScale = zoomPanState.scale
                                val targetScale = 3f
                                val hStart = zoomPanState.horizontalState.value.toFloat()
                                zoomPanState.listState.layoutInfo.visibleItemsInfo.firstOrNull()
                                    ?: return@launch
                                val pinOffsetStart = zoomPanState.listState.firstVisibleItemScrollOffset.toFloat()

                                var lastH = hStart
                                var lastVOffset = pinOffsetStart

                                animate(startScale, targetScale) { value, _ ->
                                    val zoomFactor = value / startScale
                                    val hTarget = hStart * zoomFactor + centroid.x * (zoomFactor - 1)
                                    val vOffsetTarget = (pinOffsetStart + centroid.y) * zoomFactor - centroid.y

                                    zoomPanState.scale = value
                                    zoomPanState.horizontalState.dispatchRawDelta(hTarget - lastH)
                                    zoomPanState.listState.dispatchRawDelta(vOffsetTarget - lastVOffset)

                                    lastH = hTarget
                                    lastVOffset = vOffsetTarget
                                }
                            }
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    flingJob.value?.cancel()
                    isFlinging = false
                    velocityTracker.resetTracking()
                    velocityTracker.addPosition(down.uptimeMillis, down.position)

                    val activeDragHandle = getHandleAtPosition(down.position.x, down.position.y)
                    if (activeDragHandle != DragHandle.NONE) {
                        down.consume()
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }

                    var isLongPressTriggered = false
                    var longPressJob: Job? = null
                    var currentPointerPosition = down.position

                    if (activeDragHandle == DragHandle.NONE) {
                        longPressJob = coroutineScope.launch {
                            delay(viewConfiguration.longPressTimeoutMillis)
                            val charAt = getCharacterAtPosition(currentPointerPosition.x, currentPointerPosition.y)
                            if (charAt != null) {
                                isLongPressTriggered = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                val range = pdfViewModel.getWordRange(charAt.first, charAt.second)
                                pdfViewModel.updateSelection(
                                    TextSelection(charAt.first, range.first, charAt.first, range.second)
                                )
                            }
                        }
                    } else {
                        pdfViewModel.activeSelection?.let { sel ->
                            if (activeDragHandle == DragHandle.LEFT) {
                                pdfViewModel.updateSelection(
                                    sel.copy(
                                        basePageIndex = sel.endPageIndex,
                                        baseIndex = sel.endIndex,
                                        extentPageIndex = sel.startPageIndex,
                                        extentIndex = sel.startIndex
                                    )
                                )
                            } else {
                                pdfViewModel.updateSelection(
                                    sel.copy(
                                        basePageIndex = sel.startPageIndex,
                                        baseIndex = sel.startIndex,
                                        extentPageIndex = sel.endPageIndex,
                                        extentIndex = sel.endIndex
                                    )
                                )
                            }
                        }
                    }

                    var event: PointerEvent
                    while (true) {
                        event = awaitPointerEvent()
                        val anyPressed = event.changes.any { it.pressed }

                        if (event.changes.any { it.isConsumed }) break
                        if (!anyPressed) {
                            if (isLongPressTriggered || activeDragHandle != DragHandle.NONE) {
                                event.changes.forEach { it.consume() }
                            }
                            break
                        }

                        if (activeDragHandle != DragHandle.NONE) {
                            val change = event.changes.first()
                            currentPointerPosition = change.position
                            val charAt = getCharacterAtPosition(change.position.x, change.position.y)
                            if (charAt != null && pdfViewModel.activeSelection != null) {
                                val sel = pdfViewModel.activeSelection!!
                                pdfViewModel.updateSelection(
                                    sel.copy(extentPageIndex = charAt.first, extentIndex = charAt.second)
                                )
                            }
                            change.consume()
                            continue
                        }

                        if (event.changes.size > 1) {
                            longPressJob?.cancel()
                            if (pdfViewModel.isTopBarVisible && !pdfViewModel.isInteractingWithSlider) {
                                pdfViewModel.updateTopBarVisibility(false)
                            }

                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = true)

                            val oldScale = zoomPanState.scale
                            zoomPanState.scale = (zoomPanState.scale * zoomChange).coerceIn(0.5f, 10f)
                            val actualZoomFactor = zoomPanState.scale / oldScale

                            val hZoomDelta = (zoomPanState.horizontalState.value + centroid.x) * (actualZoomFactor - 1)
                            val vZoomDelta = (zoomPanState.listState.firstVisibleItemScrollOffset + centroid.y) * (actualZoomFactor - 1)

                            zoomPanState.horizontalState.dispatchRawDelta(hZoomDelta - panChange.x)
                            zoomPanState.listState.dispatchRawDelta(vZoomDelta - panChange.y)

                            event.changes.forEach { it.consume() }
                        } else {
                            val change = event.changes.first()
                            currentPointerPosition = change.position
                            val dragDistance = (change.position - down.position).getDistance()

                            if (dragDistance > viewConfiguration.touchSlop && !isLongPressTriggered) {
                                longPressJob?.cancel()
                            }

                            if (isLongPressTriggered) {
                                val charAt = getCharacterAtPosition(change.position.x, change.position.y)
                                if (charAt != null && pdfViewModel.activeSelection != null) {
                                    val sel = pdfViewModel.activeSelection!!
                                    val range = pdfViewModel.getWordRange(charAt.first, charAt.second)
                                    val isBackward = charAt.first < sel.basePageIndex ||
                                        (charAt.first == sel.basePageIndex && charAt.second < sel.baseIndex)
                                    val newExtentIndex = if (isBackward) range.first else range.second
                                    pdfViewModel.updateSelection(
                                        sel.copy(extentPageIndex = charAt.first, extentIndex = newExtentIndex)
                                    )
                                }
                                change.consume()
                            } else if (dragDistance > viewConfiguration.touchSlop) {
                                if (pdfViewModel.isTopBarVisible && !pdfViewModel.isInteractingWithSlider) {
                                    pdfViewModel.updateTopBarVisibility(false)
                                }

                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                val dragAmount = change.position - change.previousPosition
                                zoomPanState.horizontalState.dispatchRawDelta(-dragAmount.x)
                                zoomPanState.listState.dispatchRawDelta(-dragAmount.y)
                                change.consume()
                            }
                        }
                    }
                    longPressJob?.cancel()

                    if (event.changes.size <= 1 && !isLongPressTriggered && activeDragHandle == DragHandle.NONE) {
                        val velocity = velocityTracker.calculateVelocity()
                        if (abs(velocity.x) > 100 || abs(velocity.y) > 100) {
                            flingJob.value = coroutineScope.launch {
                                isFlinging = true
                                try {
                                    launch { zoomPanState.horizontalState.fling(-velocity.x, splineDecay) }
                                    launch { zoomPanState.listState.fling(-velocity.y, splineDecay) }
                                } finally {
                                    isFlinging = false
                                }
                            }
                        }
                    }
                    velocityTracker.resetTracking()
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(zoomPanState.horizontalState, enabled = false)
                .onGloballyPositioned { zoomPanState.listPositionInWindow = it.positionInWindow() }
        ) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = screenWidth)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                if (pdfViewModel.isLoaded && pdfViewModel.pageCount > 0) {
                    LazyColumn(
                        state = zoomPanState.listState,
                        userScrollEnabled = false,
                        modifier = Modifier
                            .requiredWidth(screenWidth * zoomPanState.scale)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        items(pdfViewModel.pageCount) { pageIndex ->
                            PdfPageItem(
                                pageIndex = pageIndex,
                                pdfViewModel = pdfViewModel,
                                scale = zoomPanState.scale,
                                isFlinging = isFlinging,
                                viewportWidthPx = screenWidthPx,
                                viewportHeightPx = screenHeightPx
                            )
                            if (pageIndex < pdfViewModel.pageCount - 1) {
                                Spacer(modifier = Modifier.height(8.dp * zoomPanState.scale))
                            }
                        }
                    }
                } else if (pdfViewModel.isError) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Unable to load PDF",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
