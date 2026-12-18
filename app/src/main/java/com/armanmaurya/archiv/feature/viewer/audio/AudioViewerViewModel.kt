package com.armanmaurya.archiv.feature.viewer.audio

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import com.armanmaurya.archiv.core.storage.AppStorageManager
import com.armanmaurya.archiv.domain.repository.DocumentLibraryRepository
import com.armanmaurya.archiv.domain.repository.HistoryRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class AudioViewerViewModel(
    private val engine: AudioPlayerEngine,
    private val documentRepository: DocumentLibraryRepository,
    private val historyRepository: HistoryRepository,
    private val storageManager: AppStorageManager,
    private val dispatchers: DispatcherProvider
) : ViewModel() {

    var isLoading by mutableStateOf(true)
        private set
    var isError by mutableStateOf(false)
        private set

    var trackTitle by mutableStateOf("")
        private set
    var artist by mutableStateOf<String?>(null)
        private set
    var album by mutableStateOf<String?>(null)
        private set
    var albumArt by mutableStateOf<Bitmap?>(null)
        private set

    var durationMs by mutableLongStateOf(0L)
        private set
    var positionMs by mutableLongStateOf(0L)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var isLooping by mutableStateOf(false)
        private set
    var playbackSpeed by mutableFloatStateOf(1.0f)
        private set

    var isExternalDocument by mutableStateOf(false)
        private set
    var isAlreadySaved by mutableStateOf(false)
        private set
    var isSaving by mutableStateOf(false)
        private set

    private var loadedUri: Uri? = null
    private var progressJob: Job? = null
    private var isUserScrubbing = false

    fun load(uri: Uri, fallbackTitle: String, isExternal: Boolean) {
        if (loadedUri == uri) return
        loadedUri = uri
        isExternalDocument = isExternal
        trackTitle = fallbackTitle.substringBeforeLast('.', fallbackTitle)

        viewModelScope.launch {
            isLoading = true
            isError = false
            try {
                val metadata = engine.load(uri) {
                    isPlaying = engine.isPlaying()
                    if (!isLooping) {
                        positionMs = 0L
                        stopProgressLoop()
                    }
                }
                trackTitle = metadata.title?.takeIf { it.isNotBlank() }
                    ?: fallbackTitle.substringBeforeLast('.', fallbackTitle)
                artist = metadata.artist?.takeIf { it.isNotBlank() }
                album = metadata.album?.takeIf { it.isNotBlank() }
                albumArt = metadata.albumArt
                durationMs = metadata.durationMs

                if (isExternal) {
                    launch(dispatchers.io) {
                        val displayName = storageManager.getUriDisplayName(uri) ?: fallbackTitle
                        val fileSize = storageManager.getUriFileSize(uri)
                        isAlreadySaved = documentRepository.isDocumentSaved(displayName, fileSize)
                        val finalUri = documentRepository.saveExternalToDownloadsIfNeeded(uri)
                        runCatching {
                            historyRepository.logExternalAccess(
                                externalUri = finalUri.toString(),
                                displayName = displayName,
                                fileSizeBytes = fileSize
                            )
                        }
                    }
                }
            } catch (_: Exception) {
                isError = true
            } finally {
                isLoading = false
            }
        }
    }

    fun togglePlayPause() {
        if (isLoading || isError) return
        if (isPlaying) {
            engine.pause()
            isPlaying = false
            stopProgressLoop()
        } else {
            engine.play()
            if (playbackSpeed != 1.0f) {
                engine.setSpeed(playbackSpeed)
            }
            isPlaying = true
            startProgressLoop()
        }
    }

    fun onScrubStart() {
        isUserScrubbing = true
    }

    fun onScrubChange(targetMs: Long) {
        positionMs = targetMs.coerceIn(0L, durationMs.coerceAtLeast(1L))
    }

    fun onScrubFinished() {
        engine.seekTo(positionMs)
        isUserScrubbing = false
    }

    fun skipBy(deltaMs: Long) {
        if (isLoading || isError) return
        val target = (positionMs + deltaMs).coerceIn(0L, durationMs.coerceAtLeast(0L))
        positionMs = target
        engine.seekTo(target)
    }

    fun toggleLoop() {
        isLooping = !isLooping
        engine.setLooping(isLooping)
    }

    fun cycleSpeed() {
        val currentIdx = SPEED_STEPS.indexOf(playbackSpeed)
        val nextSpeed = SPEED_STEPS[(currentIdx + 1) % SPEED_STEPS.size]
        playbackSpeed = nextSpeed
        if (isPlaying) {
            engine.setSpeed(nextSpeed)
        }
    }

    fun saveExternalDocument(uri: Uri, onComplete: () -> Unit) {
        if (isSaving || isAlreadySaved) return
        viewModelScope.launch {
            isSaving = true
            try {
                documentRepository.importDocument(uri)
                isAlreadySaved = true
                onComplete()
            } catch (_: Exception) {
                // Keep UI responsive
            } finally {
                isSaving = false
            }
        }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (isActive && isPlaying) {
                if (!isUserScrubbing) {
                    positionMs = engine.currentPositionMs()
                }
                delay(200)
            }
        }
    }

    private fun stopProgressLoop() {
        progressJob?.cancel()
        progressJob = null
    }

    override fun onCleared() {
        super.onCleared()
        stopProgressLoop()
        engine.release()
    }

    companion object {
        private val SPEED_STEPS = listOf(1.0f, 1.25f, 1.5f, 2.0f, 0.75f)
    }
}
