package com.armanmaurya.archiv

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.svg.SvgDecoder
import com.armanmaurya.archiv.core.crash.GlobalExceptionHandler
import com.armanmaurya.archiv.core.di.appModules
import com.armanmaurya.archiv.core.thumbnail.DocumentThumbnailFetcher
import com.armanmaurya.archiv.core.thumbnail.DocumentThumbnailKeyer
import com.armanmaurya.archiv.core.thumbnail.ThumbnailStrategy
import org.koin.android.ext.android.getKoin
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class ArchivApplication : Application(), SingletonImageLoader.Factory {

    override fun onCreate() {
        super.onCreate()
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler(
            GlobalExceptionHandler(this, defaultHandler)
        )
        startKoin {
            androidContext(this@ArchivApplication)
            modules(appModules)
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val strategies: List<ThumbnailStrategy> = getKoin().getAll()
        return ImageLoader.Builder(context)
            .components {
                add(SvgDecoder.Factory())
                add(DocumentThumbnailKeyer())
                add(DocumentThumbnailFetcher.Factory(strategies))
            }
            .build()
    }
}
