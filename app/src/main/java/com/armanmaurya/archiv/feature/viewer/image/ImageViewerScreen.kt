package com.armanmaurya.archiv.feature.viewer.image

import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.request.ImageRequest
import com.armanmaurya.archiv.core.thumbnail.rememberCachedThumbnailPainter
import com.armanmaurya.archiv.feature.viewer.core.imageHero
import com.armanmaurya.archiv.feature.viewer.core.ViewerActions
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun ImageViewerScreen(
    uri: Uri,
    title: String,
    mimeType: String,
    isExternal: Boolean,
    onBackClick: () -> Unit,
    viewModel: ImageViewerViewModel = koinViewModel()
) {
    val context = LocalContext.current

    LaunchedEffect(uri, isExternal) {
        viewModel.initialize(uri, isExternal)
    }

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var loadState by remember { mutableStateOf<AsyncImagePainter.State?>(null) }
    var controlsAppeared by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        controlsAppeared = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { viewModel.toggleTopBar() },
                        onDoubleTap = {
                            if (scale > 1.1f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.5f
                            }
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(1f, 6f)
                        scale = newScale
                        offset = if (newScale > 1f) {
                            offset + pan
                        } else {
                            Offset.Zero
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            // The grid thumbnail is already decoded in memory: draw it from the hero's first frame
            // (AsyncImage itself draws nothing until its request resolves) and take the image's
            // aspect ratio from it before the full image loads.
            val cachedThumbnail = rememberCachedThumbnailPainter(uri.toString())
            val placeholderAspect = cachedThumbnail?.intrinsicSize
                ?.takeIf { it.isSpecified && it.width > 0f && it.height > 0f }
                ?.let { it.width / it.height }
            val loadedAspect = (loadState as? AsyncImagePainter.State.Success)
                ?.painter?.intrinsicSize
                ?.takeIf { it.isSpecified && it.width > 0f && it.height > 0f }
                ?.let { it.width / it.height }
            val aspectRatio = loadedAspect ?: placeholderAspect
            // Box is sized to the image's own aspect ratio, so Crop shows the whole photo at rest,
            // and the grid's square center crop while the hero is still square.
            val contentScale = if (aspectRatio != null) ContentScale.Crop else ContentScale.Fit
            Box(
                modifier = Modifier
                    .then(
                        if (aspectRatio != null) {
                            Modifier.aspectRatio(aspectRatio)
                        } else {
                            Modifier.fillMaxSize()
                        }
                    )
                    .imageHero(
                        key = "image-hero-$uri",
                        restCorner = 0.dp,
                        otherEndCorner = 12.dp
                    )
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
            ) {
                if (cachedThumbnail != null && loadState !is AsyncImagePainter.State.Success) {
                    Image(
                        painter = cachedThumbnail,
                        contentDescription = null,
                        contentScale = contentScale,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(uri)
                        .build(),
                    contentDescription = title,
                    contentScale = contentScale,
                    onState = { loadState = it },
                    modifier = Modifier.fillMaxSize()
                )
            }

            when (loadState) {
                is AsyncImagePainter.State.Loading -> if (cachedThumbnail == null) {
                    LoadingIndicator(color = MaterialTheme.colorScheme.primary)
                }
                is AsyncImagePainter.State.Error -> {
                    Text(
                        text = "Unable to load image",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                else -> {}
            }
        }

        AnimatedVisibility(
            visible = viewModel.isTopBarVisible && controlsAppeared,
            enter = fadeIn(tween(240)) + slideInVertically(initialOffsetY = { -it / 2 }),
            exit = fadeOut(tween(150)) + slideOutVertically(targetOffsetY = { -it / 2 }),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                    shape = CircleShape,
                    tonalElevation = 4.dp
                ) {
                    IconButton(
                        onClick = onBackClick,
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                        shape = CircleShape,
                        tonalElevation = 4.dp
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                        )
                    }
                }

                if (viewModel.isExternalDocument && !viewModel.isAlreadySaved) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                        shape = CircleShape,
                        tonalElevation = 4.dp
                    ) {
                        if (viewModel.isSaving) {
                            Box(
                                modifier = Modifier.size(48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                LoadingIndicator(
                                    modifier = Modifier.size(24.dp),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    viewModel.saveExternalDocument(uri) {
                                        Toast.makeText(context, "Saved to Archiv", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                shapes = IconButtonDefaults.shapes(),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Save,
                                    contentDescription = "Save to Archiv",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                } else {
                    // Keeps the filename pill centered when no right action is shown
                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.size(48.dp))
                }
            }
        }

        AnimatedVisibility(
            visible = viewModel.isTopBarVisible && controlsAppeared,
            enter = fadeIn(tween(240)) + slideInVertically(initialOffsetY = { it / 2 }),
            exit = fadeOut(tween(150)) + slideOutVertically(targetOffsetY = { it / 2 }),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                shape = CircleShape,
                tonalElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            ViewerActions.openWithExternalApp(context, uri, mimeType)
                        },
                        shapes = IconButtonDefaults.shapes()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open with"
                        )
                    }
                    FilledTonalIconButton(
                        onClick = {
                            ViewerActions.shareDocument(context, uri, mimeType, "Share image")
                        },
                        shapes = IconButtonDefaults.shapes()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share"
                        )
                    }
                }
            }
        }
    }
}
