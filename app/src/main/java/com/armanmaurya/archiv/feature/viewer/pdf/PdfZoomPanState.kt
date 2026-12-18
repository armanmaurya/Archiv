package com.armanmaurya.archiv.feature.viewer.pdf

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@Stable
class PdfZoomPanState(
    val listState: LazyListState,
    val horizontalState: ScrollState
) {
    var scale by mutableFloatStateOf(1f)
    var listPositionInWindow by mutableStateOf(Offset.Zero)

    suspend fun reset() {
        coroutineScope {
            launch {
                animate(scale, 1f) { value, _ ->
                    scale = value
                }
            }
            launch { horizontalState.animateScrollTo(0) }
            launch { listState.animateScrollToItem(listState.firstVisibleItemIndex, 0) }
        }
    }
}

@Composable
fun rememberPdfZoomPanState(
    listState: LazyListState = rememberLazyListState(),
    horizontalState: ScrollState = rememberScrollState()
) = remember { PdfZoomPanState(listState, horizontalState) }

suspend fun ScrollState.fling(
    initialVelocity: Float,
    decay: DecayAnimationSpec<Float>
) {
    var lastValue = value.toFloat()
    scroll {
        Animatable(initialValue = lastValue).animateDecay(initialVelocity, decay) {
            val delta = value - lastValue
            scrollBy(delta)
            lastValue = value
        }
    }
}

suspend fun LazyListState.fling(
    initialVelocity: Float,
    decay: DecayAnimationSpec<Float>
) {
    var lastValue = 0f
    scroll {
        Animatable(initialValue = 0f).animateDecay(initialVelocity, decay) {
            val delta = value - lastValue
            scrollBy(delta)
            lastValue = value
        }
    }
}
