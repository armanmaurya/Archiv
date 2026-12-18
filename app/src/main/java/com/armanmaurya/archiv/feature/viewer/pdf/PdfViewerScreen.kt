package com.armanmaurya.archiv.feature.viewer.pdf

import android.content.res.Configuration
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.armanmaurya.archiv.feature.viewer.core.WindowBrightnessEffect
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PdfViewerScreen(
    uri: Uri,
    title: String,
    mimeType: String = "application/pdf",
    isExternal: Boolean = false,
    pdfViewModel: PdfViewerViewModel = koinViewModel(),
    onBackClick: () -> Unit
) {
    WindowBrightnessEffect(
        manualBrightness = pdfViewModel.manualBrightness,
        isAutoBrightness = pdfViewModel.isAutoBrightness
    )

    LaunchedEffect(uri) {
        pdfViewModel.loadDocument(uri = uri, isExternal = isExternal)
    }

    val zoomPanState = rememberPdfZoomPanState()
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val screenWidth = configuration.screenWidthDp.dp
    val screenWidthPx = with(density) { screenWidth.roundToPx() }
    val screenHeightPx = with(density) { configuration.screenHeightDp.dp.roundToPx() }

    LaunchedEffect(pdfViewModel.currentSearchIndex) {
        val index = pdfViewModel.currentSearchIndex
        if (index in pdfViewModel.searchResults.indices) {
            zoomPanState.listState.animateScrollToItem(pdfViewModel.searchResults[index].pageIndex)
        }
    }

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(pdfViewModel.isSearchActive) {
        if (pdfViewModel.isSearchActive) {
            delay(100)
            focusRequester.requestFocus()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        if (!pdfViewModel.isLoaded && !pdfViewModel.isError) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                LoadingIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }

        PdfViewport(
            pdfViewModel = pdfViewModel,
            zoomPanState = zoomPanState,
            screenWidth = screenWidth,
            screenWidthPx = screenWidthPx,
            screenHeightPx = screenHeightPx
        )

        PdfSelectionActionBar(pdfViewModel = pdfViewModel)

        var topControlsHeightPx by remember { mutableIntStateOf(0) }
        var bottomControlsHeightPx by remember { mutableIntStateOf(0) }

        PdfTopControlsOverlay(
            title = title,
            uri = uri,
            pdfViewModel = pdfViewModel,
            onBackClick = onBackClick,
            onMeasuredHeightPx = { topControlsHeightPx = it }
        )

        PdfBottomControlsOverlay(
            uri = uri,
            mimeType = mimeType,
            pdfViewModel = pdfViewModel,
            onMeasuredHeightPx = { bottomControlsHeightPx = it }
        )

        PdfSearchBarOverlay(
            pdfViewModel = pdfViewModel,
            focusRequester = focusRequester
        )

        PdfPageScrubberOverlay(
            isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE,
            topControlsHeightPx = topControlsHeightPx,
            bottomControlsHeightPx = bottomControlsHeightPx,
            screenWidthPx = screenWidthPx,
            pdfViewModel = pdfViewModel,
            zoomPanState = zoomPanState
        )
    }
}
