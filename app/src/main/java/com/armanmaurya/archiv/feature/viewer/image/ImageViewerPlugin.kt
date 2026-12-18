package com.armanmaurya.archiv.feature.viewer.image

import androidx.compose.runtime.Composable
import com.armanmaurya.archiv.core.format.DocumentFormat
import com.armanmaurya.archiv.feature.viewer.core.DocumentViewerPlugin
import com.armanmaurya.archiv.feature.viewer.core.ViewerRequest

class ImageViewerPlugin : DocumentViewerPlugin {
    override fun supports(format: DocumentFormat, mimeType: String): Boolean {
        return format == DocumentFormat.IMAGE
    }

    @Composable
    override fun Content(request: ViewerRequest, onBackClick: () -> Unit) {
        ImageViewerScreen(
            uri = request.uri,
            title = request.title,
            mimeType = request.mimeType,
            isExternal = request.isExternal,
            onBackClick = onBackClick
        )
    }
}
