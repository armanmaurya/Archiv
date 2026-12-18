package com.armanmaurya.archiv.feature.viewer.audio

import android.net.Uri
import com.armanmaurya.archiv.MainDispatcherRule
import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import com.armanmaurya.archiv.core.storage.AppStorageManager
import com.armanmaurya.archiv.domain.repository.DocumentLibraryRepository
import com.armanmaurya.archiv.domain.repository.HistoryRepository
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AudioViewerViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val testDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
        override val default: CoroutineDispatcher = Dispatchers.Unconfined
    }

    @Test
    fun `load populates metadata and controls play pause seek loop and speed`() = runTest {
        val uri = mockk<Uri>()
        val engine = mockk<AudioPlayerEngine>(relaxed = true) {
            coEvery { load(uri, any()) } returns AudioTrackMetadata(
                title = "Midnight",
                artist = "Synth",
                album = "Echoes",
                durationMs = 120_000L,
                albumArt = null
            )
        }
        val viewModel = AudioViewerViewModel(
            engine = engine,
            documentRepository = mockk<DocumentLibraryRepository>(relaxed = true),
            historyRepository = mockk<HistoryRepository>(relaxed = true),
            storageManager = mockk<AppStorageManager>(relaxed = true),
            dispatchers = testDispatchers
        )

        viewModel.load(uri = uri, fallbackTitle = "song.mp3", isExternal = false)

        assertFalse(viewModel.isLoading)
        assertFalse(viewModel.isError)
        assertEquals("Midnight", viewModel.trackTitle)
        assertEquals("Synth", viewModel.artist)
        assertEquals("Echoes", viewModel.album)
        assertEquals(120_000L, viewModel.durationMs)

        viewModel.togglePlayPause()
        assertTrue(viewModel.isPlaying)
        verify { engine.play() }

        viewModel.skipBy(10_000L)
        assertEquals(10_000L, viewModel.positionMs)
        verify { engine.seekTo(10_000L) }

        viewModel.toggleLoop()
        assertTrue(viewModel.isLooping)
        verify { engine.setLooping(true) }

        viewModel.cycleSpeed()
        assertEquals(1.25f, viewModel.playbackSpeed)
        verify { engine.setSpeed(1.25f) }

        viewModel.togglePlayPause()
        assertFalse(viewModel.isPlaying)
        verify { engine.pause() }
    }

    @Test
    fun `formatAudioTime formats minutes and zero-padded seconds`() {
        assertEquals("0:00", formatAudioTime(0L))
        assertEquals("0:09", formatAudioTime(9_000L))
        assertEquals("2:05", formatAudioTime(125_000L))
    }
}
