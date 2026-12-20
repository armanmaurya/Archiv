package com.armanmaurya.archiv.feature.viewer.pdf

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.armanmaurya.archiv.feature.viewer.components.BrightnessSlider
import com.armanmaurya.archiv.feature.viewer.components.TopBar
import com.armanmaurya.archiv.feature.viewer.core.ViewerActions
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

@Composable
fun BoxScope.PdfSelectionActionBar(
    pdfViewModel: PdfViewerViewModel
) {
    val context = LocalContext.current
    AnimatedVisibility(
        visible = pdfViewModel.activeSelection != null,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(bottom = 32.dp)
    ) {
        ElevatedCard(
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { pdfViewModel.selectAll() }) {
                    Text("Select All", style = MaterialTheme.typography.labelLarge)
                }
                TextButton(
                    onClick = {
                        val text = pdfViewModel.extractSelectedText()
                        if (text.isNotEmpty()) {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Copied Text", text))
                            Toast.makeText(context, "Text copied", Toast.LENGTH_SHORT).show()
                            pdfViewModel.clearSelection()
                        }
                    }
                ) {
                    Text("Copy", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BoxScope.PdfTopControlsOverlay(
    title: String,
    uri: Uri,
    pdfViewModel: PdfViewerViewModel,
    onBackClick: () -> Unit,
    onMeasuredHeightPx: (Int) -> Unit
) {
    val context = LocalContext.current
    val visible = pdfViewModel.isTopBarVisible && pdfViewModel.activeSelection == null && !pdfViewModel.isSearchActive
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { onMeasuredHeightPx(it.size.height) }
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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

                if (pdfViewModel.isExternalDocument && !pdfViewModel.isAlreadySaved) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                        shape = CircleShape,
                        tonalElevation = 4.dp
                    ) {
                        if (pdfViewModel.isSaving) {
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
                                    pdfViewModel.saveExternalDocument(uri) {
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
                    Spacer(modifier = Modifier.size(48.dp))
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                shape = CircleShape,
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                BrightnessSlider(
                    manualBrightness = pdfViewModel.manualBrightness,
                    isAutoBrightness = pdfViewModel.isAutoBrightness,
                    onBrightnessChange = { pdfViewModel.updateBrightness(it) },
                    onToggleAuto = { pdfViewModel.toggleAutoBrightness(true) },
                    onInteractionFinished = { pdfViewModel.updateSliderInteraction(false) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BoxScope.PdfBottomControlsOverlay(
    uri: Uri,
    mimeType: String,
    pdfViewModel: PdfViewerViewModel,
    onMeasuredHeightPx: (Int) -> Unit
) {
    val context = LocalContext.current
    val visible = pdfViewModel.isTopBarVisible && pdfViewModel.activeSelection == null && !pdfViewModel.isSearchActive
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        modifier = Modifier.align(Alignment.BottomCenter)
    ) {
        Box(
            modifier = Modifier
                .onGloballyPositioned { onMeasuredHeightPx(it.size.height) }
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
                        onClick = { pdfViewModel.openSearch() },
                        shapes = IconButtonDefaults.shapes()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search"
                        )
                    }
                    FilledTonalIconButton(
                        onClick = {
                            ViewerActions.shareDocument(context, uri, mimeType, "Share PDF")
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BoxScope.PdfSearchBarOverlay(
    pdfViewModel: PdfViewerViewModel,
    focusRequester: FocusRequester
) {
    AnimatedVisibility(
        visible = pdfViewModel.isSearchActive,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        modifier = Modifier.align(Alignment.BottomCenter)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextField(
                        value = pdfViewModel.searchQuery,
                        onValueChange = { pdfViewModel.onSearchQueryChanged(it) },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester),
                        placeholder = { Text("Search...") },
                        trailingIcon = {
                            if (pdfViewModel.isSearching) {
                                LoadingIndicator(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .padding(2.dp)
                                )
                            }
                        },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            disabledContainerColor = Color.Transparent
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { })
                    )

                    IconButton(onClick = { pdfViewModel.closeSearch() }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Search",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (pdfViewModel.searchResults.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "${pdfViewModel.currentSearchIndex + 1} / ${pdfViewModel.searchResults.size}",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        IconButton(onClick = { pdfViewModel.previousSearchResult() }) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowUp,
                                contentDescription = "Previous",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { pdfViewModel.nextSearchResult() }) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Next",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoxScope.PdfPageScrubberOverlay(
    isLandscape: Boolean,
    topControlsHeightPx: Int,
    bottomControlsHeightPx: Int,
    screenWidthPx: Int,
    pdfViewModel: PdfViewerViewModel,
    zoomPanState: PdfZoomPanState
) {
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val visible = pdfViewModel.isTopBarVisible && pdfViewModel.activeSelection == null && !pdfViewModel.isSearchActive

    AnimatedVisibility(
        visible = visible,
        enter = (if (isLandscape) slideInVertically(initialOffsetY = { it }) else slideInHorizontally(initialOffsetX = { it })) + fadeIn(),
        exit = (if (isLandscape) slideOutVertically(targetOffsetY = { it }) else slideOutHorizontally(targetOffsetX = { it })) + fadeOut(),
        modifier = Modifier
            .align(if (isLandscape) Alignment.BottomCenter else Alignment.TopEnd)
            .padding(
                end = 16.dp,
                start = if (isLandscape) 16.dp else 0.dp,
                top = if (isLandscape) 0.dp else if (topControlsHeightPx > 0) with(density) { topControlsHeightPx.toDp() } + 24.dp else 160.dp,
                bottom = if (isLandscape) {
                    if (bottomControlsHeightPx > 0) with(density) { bottomControlsHeightPx.toDp() } + 16.dp else 80.dp
                } else {
                    if (bottomControlsHeightPx > 0) with(density) { bottomControlsHeightPx.toDp() } + 24.dp else 48.dp
                }
            )
    ) {
        val scrollProgress by remember {
            derivedStateOf {
                if (pdfViewModel.pageCount > 0) {
                    val info = zoomPanState.listState.layoutInfo
                    val firstVisible = info.visibleItemsInfo.firstOrNull()
                    if (firstVisible != null) {
                        when {
                            !zoomPanState.listState.canScrollForward -> 1f
                            !zoomPanState.listState.canScrollBackward -> 0f
                            else -> {
                                val index = firstVisible.index
                                val offset = zoomPanState.listState.firstVisibleItemScrollOffset
                                val size = firstVisible.size.coerceAtLeast(1).toFloat()
                                val fraction = offset / size
                                val viewportHeight = (info.viewportEndOffset - info.viewportStartOffset).toFloat()
                                val viewportPages = viewportHeight / size
                                val maxScrollablePages = max(0.001f, pdfViewModel.pageCount.toFloat() - viewportPages)
                                ((index + fraction) / maxScrollablePages).coerceIn(0f, 1f)
                            }
                        }
                    } else 0f
                } else 0f
            }
        }

        val currentPage by remember {
            derivedStateOf {
                if (pdfViewModel.pageCount > 0) {
                    val firstVisible = zoomPanState.listState.layoutInfo.visibleItemsInfo.firstOrNull()
                    if (firstVisible != null) firstVisible.index + 1 else 1
                } else 0
            }
        }

        fun onScrub(newValue: Float) {
            pdfViewModel.updateSliderInteraction(true)
            coroutineScope.launch {
                val info = zoomPanState.listState.layoutInfo
                val firstVisible = info.visibleItemsInfo.firstOrNull()
                val size = firstVisible?.size?.coerceAtLeast(1)?.toFloat() ?: 100f
                val viewportHeight = (info.viewportEndOffset - info.viewportStartOffset).toFloat()
                val viewportPages = viewportHeight / size
                val maxScrollablePages = max(0.001f, pdfViewModel.pageCount.toFloat() - viewportPages)

                val targetContinuousPage = newValue * maxScrollablePages
                val targetIndex = targetContinuousPage.toInt().coerceIn(0, max(0, pdfViewModel.pageCount - 1))
                val fraction = targetContinuousPage - targetIndex

                val pageSize = pdfViewModel.pageSizes[targetIndex]
                val aspectRatio = if (pageSize != null && pageSize.height > 0) {
                    pageSize.width.toFloat() / pageSize.height
                } else {
                    1f / 1.414f
                }
                val renderedWidthPx = screenWidthPx * zoomPanState.scale
                val estimatedHeightPx = renderedWidthPx / aspectRatio
                val targetOffsetPx = (fraction * estimatedHeightPx).toInt()
                zoomPanState.listState.scrollToItem(targetIndex, targetOffsetPx)
            }
        }

        var sliderSizePx by remember { mutableIntStateOf(0) }
        val sliderColors = SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.primary,
            activeTrackColor = MaterialTheme.colorScheme.primary,
            inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
        )

        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        coroutineScope.launch {
                            zoomPanState.listState.animateScrollToItem(max(0, currentPage - 2))
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f), CircleShape)
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous page", tint = MaterialTheme.colorScheme.primary)
                }

                Spacer(modifier = Modifier.width(12.dp))

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f), CircleShape)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (pdfViewModel.pageCount > 0) {
                        Text("$currentPage", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .onGloballyPositioned { sliderSizePx = it.size.width },
                        contentAlignment = Alignment.Center
                    ) {
                        val sliderState = rememberSliderState(value = scrollProgress, trackRange = 0f..1f)
                        sliderState.value = scrollProgress
                        Slider(
                            state = sliderState,
                            onValueChange = ::onScrub,
                            onValueChangeFinished = { pdfViewModel.updateSliderInteraction(false) },
                            colors = sliderColors
                        )
                    }
                    if (pdfViewModel.pageCount > 0) {
                        Text("${pdfViewModel.pageCount}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                IconButton(
                    onClick = {
                        coroutineScope.launch {
                            zoomPanState.listState.animateScrollToItem(min(pdfViewModel.pageCount - 1, currentPage))
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f), CircleShape)
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next page", tint = MaterialTheme.colorScheme.primary)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .width(48.dp)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                IconButton(
                    onClick = {
                        coroutineScope.launch {
                            zoomPanState.listState.animateScrollToItem(max(0, currentPage - 2))
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f), CircleShape)
                ) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Previous page", tint = MaterialTheme.colorScheme.primary)
                }

                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f), CircleShape)
                        .padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (pdfViewModel.pageCount > 0) {
                        Text(
                            text = "$currentPage",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .onGloballyPositioned { sliderSizePx = it.size.height },
                        contentAlignment = Alignment.Center
                    ) {
                        if (sliderSizePx > 0) {
                            val sliderHeightDp = with(density) { sliderSizePx.toDp() }
                            val sliderState = rememberSliderState(value = scrollProgress, trackRange = 0f..1f)
                            sliderState.value = scrollProgress
                            Slider(
                                state = sliderState,
                                onValueChange = ::onScrub,
                                onValueChangeFinished = { pdfViewModel.updateSliderInteraction(false) },
                                modifier = Modifier
                                    .requiredWidth(sliderHeightDp)
                                    .rotate(90f),
                                colors = sliderColors
                            )
                        }
                    }

                    if (pdfViewModel.pageCount > 0) {
                        Text(
                            text = "${pdfViewModel.pageCount}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                IconButton(
                    onClick = {
                        coroutineScope.launch {
                            zoomPanState.listState.animateScrollToItem(min(pdfViewModel.pageCount - 1, currentPage))
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f), CircleShape)
                ) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Next page", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
