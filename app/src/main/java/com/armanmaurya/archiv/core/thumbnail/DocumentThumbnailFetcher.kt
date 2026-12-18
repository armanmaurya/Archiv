package com.armanmaurya.archiv.core.thumbnail

import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.key.Keyer
import coil3.request.Options

/**
 * Resolves a [DocumentThumbnailRequest] to the first matching [ThumbnailStrategy] and feeds the
 * rendered bitmap into Coil's memory-cached image pipeline.
 */
class DocumentThumbnailFetcher(
    private val data: DocumentThumbnailRequest,
    private val strategies: List<ThumbnailStrategy>
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val strategy = strategies.firstOrNull { it.supports(data.format) } ?: return null
        val bitmap = strategy.generate(data) ?: return null
        return ImageFetchResult(
            image = bitmap.asImage(),
            isSampled = true,
            dataSource = DataSource.DISK
        )
    }

    class Factory(
        private val strategies: List<ThumbnailStrategy>
    ) : Fetcher.Factory<DocumentThumbnailRequest> {
        override fun create(
            data: DocumentThumbnailRequest,
            options: Options,
            imageLoader: ImageLoader
        ): Fetcher {
            return DocumentThumbnailFetcher(data, strategies)
        }
    }
}

class DocumentThumbnailKeyer : Keyer<DocumentThumbnailRequest> {
    override fun key(data: DocumentThumbnailRequest, options: Options): String {
        return "doc_thumb:${data.id}:${data.modifiedAtMillis}:${data.targetWidthPx}x${data.targetHeightPx}"
    }
}
