package com.armanmaurya.archiv.feature.viewer.core

import android.net.Uri
import androidx.compose.runtime.Composable
import com.armanmaurya.archiv.core.format.DocumentFormat

/**
 * Immutable input passed to any viewer implementation registered in [DocumentViewerRegistry].
 */
data class ViewerRequest(
    val uri: Uri,
    val title: String,
    val mimeType: String,
    val format: DocumentFormat,
    val isExternal: Boolean
)

/**
 * Pluggable viewer contract. Each supported document format registers an implementation
 * in Koin so adding new viewers requires zero changes to navigation or library screens.
 */
interface DocumentViewerPlugin {
    fun supports(format: DocumentFormat, mimeType: String): Boolean

    @Composable
    fun Content(
        request: ViewerRequest,
        onBackClick: () -> Unit
    )
}
