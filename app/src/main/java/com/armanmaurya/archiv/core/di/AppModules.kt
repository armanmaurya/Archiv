package com.armanmaurya.archiv.core.di

import com.armanmaurya.archiv.core.coroutines.DefaultDispatcherProvider
import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import com.armanmaurya.archiv.core.format.MimeTypeResolver
import com.armanmaurya.archiv.core.storage.AppStorageManager
import com.armanmaurya.archiv.core.storage.DownloadsExporter
import com.armanmaurya.archiv.core.thumbnail.AudioThumbnailStrategy
import com.armanmaurya.archiv.core.thumbnail.ImageThumbnailStrategy
import com.armanmaurya.archiv.core.thumbnail.PdfThumbnailStrategy
import com.armanmaurya.archiv.core.thumbnail.ThumbnailStrategy
import com.armanmaurya.archiv.data.local.ArchivDatabase
import com.armanmaurya.archiv.data.repository.DataStoreSettingsRepository
import com.armanmaurya.archiv.data.repository.GithubUpdateRepository
import com.armanmaurya.archiv.data.repository.RoomDocumentLibraryRepository
import com.armanmaurya.archiv.data.repository.RoomHistoryRepository
import com.armanmaurya.archiv.data.repository.RoomTagRepository
import com.armanmaurya.archiv.data.repository.ZipBackupRepository
import com.armanmaurya.archiv.domain.repository.BackupRepository
import com.armanmaurya.archiv.domain.repository.DocumentLibraryRepository
import com.armanmaurya.archiv.domain.repository.HistoryRepository
import com.armanmaurya.archiv.domain.repository.SettingsRepository
import com.armanmaurya.archiv.domain.repository.TagRepository
import com.armanmaurya.archiv.domain.repository.UpdateRepository
import com.armanmaurya.archiv.feature.update.UpdateViewModel
import com.armanmaurya.archiv.feature.scanner.pdf.ScannedPdfGenerator
import com.armanmaurya.archiv.feature.viewer.archive.ArchiveInspectorEngine
import com.armanmaurya.archiv.feature.viewer.archive.ArchiveViewerPlugin
import com.armanmaurya.archiv.feature.viewer.archive.ArchiveViewerViewModel
import com.armanmaurya.archiv.feature.viewer.audio.AudioPlayerEngine
import com.armanmaurya.archiv.feature.viewer.audio.AudioViewerPlugin
import com.armanmaurya.archiv.feature.viewer.audio.AudioViewerViewModel
import com.armanmaurya.archiv.feature.viewer.core.DocumentViewerPlugin
import com.armanmaurya.archiv.feature.viewer.core.DocumentViewerRegistry
import com.armanmaurya.archiv.feature.viewer.csv.CsvTableViewerPlugin
import com.armanmaurya.archiv.feature.viewer.image.ImageViewerPlugin
import com.armanmaurya.archiv.feature.viewer.image.ImageViewerViewModel
import com.armanmaurya.archiv.feature.viewer.markdown.MarkdownViewerPlugin
import com.armanmaurya.archiv.feature.viewer.pdf.PdfDocumentEngine
import com.armanmaurya.archiv.feature.viewer.pdf.PdfViewerPlugin
import com.armanmaurya.archiv.feature.viewer.pdf.PdfViewerViewModel
import com.armanmaurya.archiv.feature.viewer.text.TextViewerPlugin
import com.armanmaurya.archiv.feature.viewer.text.TextViewerViewModel
import com.armanmaurya.archiv.feature.documents.DocumentViewModel
import com.armanmaurya.archiv.feature.recents.RecentsViewModel
import com.armanmaurya.archiv.feature.scanner.ScannerViewModel
import com.armanmaurya.archiv.feature.settings.BackupViewModel
import com.armanmaurya.archiv.feature.settings.SettingsViewModel
import kotlinx.serialization.json.Json
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val coreModule = module {
    single<DispatcherProvider> { DefaultDispatcherProvider() }
    single { Json { ignoreUnknownKeys = true; prettyPrint = true } }
    single { MimeTypeResolver(androidContext()) }
    single { AppStorageManager(androidContext()) }
    single { DownloadsExporter(androidContext(), get(), get(), get()) }
}

val databaseModule = module {
    single { ArchivDatabase.getInstance(androidContext()) }
    single { get<ArchivDatabase>().documentDao() }
    single { get<ArchivDatabase>().tagDao() }
    single { get<ArchivDatabase>().documentTagDao() }
    single { get<ArchivDatabase>().documentHistoryDao() }
    single { androidContext().settingsDataStore }
}

val thumbnailModule = module {
    singleOf(::PdfThumbnailStrategy) { bind<ThumbnailStrategy>() }
    singleOf(::ImageThumbnailStrategy) { bind<ThumbnailStrategy>() }
    singleOf(::AudioThumbnailStrategy) { bind<ThumbnailStrategy>() }
}

val repositoryModule = module {
    singleOf(::RoomDocumentLibraryRepository) { bind<DocumentLibraryRepository>() }
    singleOf(::RoomTagRepository) { bind<TagRepository>() }
    singleOf(::RoomHistoryRepository) { bind<HistoryRepository>() }
    single<BackupRepository> {
        ZipBackupRepository(
            appContext = androidContext(),
            documentDao = get(),
            tagDao = get(),
            documentTagDao = get(),
            dispatchers = get(),
            json = get()
        )
    }
    singleOf(::DataStoreSettingsRepository) { bind<SettingsRepository>() }
    singleOf(::GithubUpdateRepository) { bind<UpdateRepository>() }
}

val scannerModule = module {
    single { ScannedPdfGenerator(androidContext(), get()) }
}

val viewerModule = module {
    factory { PdfDocumentEngine(androidContext(), get()) }
    factory { AudioPlayerEngine(androidContext(), get()) }
    factory { ArchiveInspectorEngine(androidContext(), get()) }
    singleOf(::PdfViewerPlugin) { bind<DocumentViewerPlugin>() }
    singleOf(::ImageViewerPlugin) { bind<DocumentViewerPlugin>() }
    singleOf(::MarkdownViewerPlugin) { bind<DocumentViewerPlugin>() }
    singleOf(::CsvTableViewerPlugin) { bind<DocumentViewerPlugin>() }
    singleOf(::TextViewerPlugin) { bind<DocumentViewerPlugin>() }
    singleOf(::AudioViewerPlugin) { bind<DocumentViewerPlugin>() }
    singleOf(::ArchiveViewerPlugin) { bind<DocumentViewerPlugin>() }
    single { DocumentViewerRegistry(getAll()) }
}

val viewModelModule = module {
    viewModelOf(::DocumentViewModel)
    viewModelOf(::RecentsViewModel)
    viewModelOf(::SettingsViewModel)
    viewModel { UpdateViewModel(get(), get()) }
    viewModelOf(::BackupViewModel)
    viewModelOf(::ScannerViewModel)
    viewModelOf(::PdfViewerViewModel)
    viewModelOf(::ImageViewerViewModel)
    viewModelOf(::AudioViewerViewModel)
    viewModelOf(::ArchiveViewerViewModel)
    viewModel { TextViewerViewModel(androidContext(), get(), get(), get(), get()) }
}

val appModules = listOf(
    coreModule,
    databaseModule,
    thumbnailModule,
    repositoryModule,
    scannerModule,
    viewerModule,
    viewModelModule
)
