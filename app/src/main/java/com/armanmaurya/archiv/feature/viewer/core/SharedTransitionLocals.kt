package com.armanmaurya.archiv.feature.viewer.core

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

val LocalAnimatedVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

val LocalImageHeroSource = compositionLocalOf { "documents" }

@OptIn(ExperimentalSharedTransitionApi::class)
private val HeroBoundsTransform = BoundsTransform { _, _ ->
    spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )
}

/**
 * True hero (`sharedElement`) for an image that flies between a grid thumbnail and the viewer.
 *
 * Only the destination's content is drawn while it flies, so nothing crossfades. The content is
 * re-measured to the animating bounds every frame: give both ends `ContentScale.Crop` and size the
 * viewer end to the image's own aspect ratio, and the picture opens from the square grid crop to
 * the full photo continuously.
 *
 * [restCorner] is this end's corner radius; [otherEndCorner] is the radius of the matching
 * element on the other screen. The radius animates between them during the transition.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.imageHero(
    key: String,
    restCorner: Dp = 0.dp,
    otherEndCorner: Dp = 0.dp
): Modifier {
    val sharedTransitionScope = LocalSharedTransitionScope.current ?: return this
    val animatedVisibilityScope = LocalAnimatedVisibilityScope.current ?: return this
    val scopedKey = "${LocalImageHeroSource.current}:$key"
    val corner by animatedVisibilityScope.transition.animateDp(
        transitionSpec = {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        },
        label = "heroCorner"
    ) { state -> if (state == EnterExitState.Visible) restCorner else otherEndCorner }

    return with(sharedTransitionScope) {
        this@imageHero.sharedElement(
            sharedContentState = rememberSharedContentState(key = scopedKey),
            animatedVisibilityScope = animatedVisibilityScope,
            boundsTransform = HeroBoundsTransform
        )
    }.graphicsLayer {
        // Only clip while rounded, so a zoomed viewer image is never cut to its rest bounds.
        val radius = corner
        clip = radius > 0.dp
        shape = RoundedCornerShape(radius)
    }
}
