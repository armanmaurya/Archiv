package com.armanmaurya.archiv.feature.viewer.pdf

import androidx.compose.runtime.Composable
import com.armanmaurya.archiv.core.format.DocumentFormat
import com.armanmaurya.archiv.feature.viewer.core.DocumentViewerPlugin
import com.armanmaurya.archiv.feature.viewer.core.ViewerRequest

class PdfViewerPlugin : DocumentViewerPlugin {
    override fun supports(format: DocumentFormat, mimeType: String): Boolean {
        return format == DocumentFormat.PDF
    }

    @Composable
    override fun Content(request: ViewerRequest, onBackClick: () -> Unit) {
        PdfViewerScreen(
            uri = request.uri,
            title = request.title,
            mimeType = request.mimeType,
            isExternal = request.isExternal,
            onBackClick = onBackClick
        )
    }
}
