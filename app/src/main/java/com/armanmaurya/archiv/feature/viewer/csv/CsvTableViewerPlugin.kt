package com.armanmaurya.archiv.feature.viewer.csv

import androidx.compose.runtime.Composable
import com.armanmaurya.archiv.core.format.DocumentFormat
import com.armanmaurya.archiv.feature.viewer.core.DocumentViewerPlugin
import com.armanmaurya.archiv.feature.viewer.core.ViewerRequest

class CsvTableViewerPlugin : DocumentViewerPlugin {

    override fun supports(format: DocumentFormat, mimeType: String): Boolean {
        val normalized = mimeType.lowercase().substringBefore(';').trim()
        return format == DocumentFormat.TEXT && normalized in CSV_MIME_TYPES
    }

    @Composable
    override fun Content(request: ViewerRequest, onBackClick: () -> Unit) {
        CsvTableViewerScreen(
            uri = request.uri,
            title = request.title,
            mimeType = request.mimeType,
            isExternal = request.isExternal,
            onBackClick = onBackClick
        )
    }

    companion object {
        private val CSV_MIME_TYPES = setOf(
            "text/csv",
            "text/comma-separated-values",
            "text/tab-separated-values"
        )
    }
}
