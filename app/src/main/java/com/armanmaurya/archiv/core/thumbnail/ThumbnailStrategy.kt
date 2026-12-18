package com.armanmaurya.archiv.core.thumbnail

import android.graphics.Bitmap
import com.armanmaurya.archiv.core.format.DocumentFormat

/**
 * Strategy interface for rendering a preview bitmap for a specific [DocumentFormat].
 */
interface ThumbnailStrategy {
    fun supports(format: DocumentFormat): Boolean
    suspend fun generate(request: DocumentThumbnailRequest): Bitmap?
}
