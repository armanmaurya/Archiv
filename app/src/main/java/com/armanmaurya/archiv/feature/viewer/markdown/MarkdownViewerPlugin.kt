package com.armanmaurya.archiv.feature.viewer.markdown

import androidx.compose.runtime.Composable
import com.armanmaurya.archiv.core.format.DocumentFormat
import com.armanmaurya.archiv.feature.viewer.core.DocumentViewerPlugin
import com.armanmaurya.archiv.feature.viewer.core.ViewerRequest

class MarkdownViewerPlugin : DocumentViewerPlugin {

    override fun supports(format: DocumentFormat, mimeType: String): Boolean {
        return format == DocumentFormat.TEXT &&
            mimeType.lowercase().substringBefore(';').trim() == "text/markdown"
    }

    @Composable
    override fun Content(request: ViewerRequest, onBackClick: () -> Unit) {
        MarkdownViewerScreen(
            uri = request.uri,
            title = request.title,
            mimeType = request.mimeType,
            isExternal = request.isExternal,
            onBackClick = onBackClick
        )
    }
}
