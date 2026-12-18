package com.armanmaurya.archiv.feature.viewer.archive

import androidx.compose.runtime.Composable
import com.armanmaurya.archiv.core.format.DocumentFormat
import com.armanmaurya.archiv.feature.viewer.core.DocumentViewerPlugin
import com.armanmaurya.archiv.feature.viewer.core.ViewerRequest

class ArchiveViewerPlugin : DocumentViewerPlugin {
    override fun supports(format: DocumentFormat, mimeType: String): Boolean {
        return format == DocumentFormat.ARCHIVE
    }

    @Composable
    override fun Content(request: ViewerRequest, onBackClick: () -> Unit) {
        ArchiveViewerScreen(
            uri = request.uri,
            title = request.title,
            mimeType = request.mimeType,
            isExternal = request.isExternal,
            onBackClick = onBackClick
        )
    }
}
