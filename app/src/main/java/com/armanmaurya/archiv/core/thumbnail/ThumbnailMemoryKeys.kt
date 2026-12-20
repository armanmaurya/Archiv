package com.armanmaurya.archiv.core.thumbnail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import coil3.compose.asPainter
import coil3.imageLoader
import coil3.memory.MemoryCache
import java.util.concurrent.ConcurrentHashMap

/**
 * Remembers the Coil memory-cache key of each thumbnail that has been shown, by file path.
 *
 * Both ends of the image hero read the decoded thumbnail through it synchronously, so the hero has
 * a picture on its very first frame (Coil's own painter starts empty and only resolves a frame or
 * more later, which flashes the loading fallback).
 */
object ThumbnailMemoryKeys {
    private val keys = ConcurrentHashMap<String, MemoryCache.Key>()

    fun record(filePath: String, key: MemoryCache.Key?) {
        if (key != null) keys[filePath] = key
    }

    fun get(filePath: String): MemoryCache.Key? = keys[filePath]
}

/** The thumbnail for [filePath] if it is still in Coil's memory cache, read synchronously. */
@Composable
fun rememberCachedThumbnailPainter(filePath: String): Painter? {
    val context = LocalContext.current
    val key = ThumbnailMemoryKeys.get(filePath)
    return remember(key) {
        key?.let { context.imageLoader.memoryCache?.get(it)?.image }
            ?.takeIf { it.width > 0 && it.height > 0 }
            ?.asPainter(context)
    }
}
