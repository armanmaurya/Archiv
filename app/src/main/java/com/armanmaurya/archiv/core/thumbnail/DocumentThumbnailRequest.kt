package com.armanmaurya.archiv.core.thumbnail

import com.armanmaurya.archiv.core.format.DocumentFormat

/**
 * Immutable Coil model representing a thumbnail request for an internal or external document.
 */
data class DocumentThumbnailRequest(
    val id: String,
    val filePath: String,
    val fileName: String,
    val modifiedAtMillis: Long,
    val format: DocumentFormat,
    val targetWidthPx: Int = DEFAULT_WIDTH_PX,
    val targetHeightPx: Int = DEFAULT_HEIGHT_PX
) {
    companion object {
        const val DEFAULT_WIDTH_PX = 216
        const val DEFAULT_HEIGHT_PX = 306
    }
}
