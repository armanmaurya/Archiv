package com.armanmaurya.archiv.feature.viewer.audio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import com.armanmaurya.archiv.core.coroutines.DispatcherProvider
import kotlinx.coroutines.withContext

data class AudioTrackMetadata(
    val title: String?,
    val artist: String?,
    val album: String?,
    val durationMs: Long,
    val albumArt: Bitmap?
)

/**
 * Lightweight audio-only playback engine backed by Android's built-in [MediaPlayer].
 */
class AudioPlayerEngine(
    private val appContext: Context,
    private val dispatchers: DispatcherProvider
) {
    private var mediaPlayer: MediaPlayer? = null

    suspend fun load(
        uri: Uri,
        onCompletion: () -> Unit
    ): AudioTrackMetadata = withContext(dispatchers.io) {
        release()

        val metadata = extractMetadata(uri)
        val player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            setDataSource(appContext, uri)
            prepare()
            setOnCompletionListener { onCompletion() }
        }
        mediaPlayer = player

        val duration = player.duration.toLong().coerceAtLeast(metadata.durationMs)
        metadata.copy(durationMs = duration)
    }

    fun play() {
        runCatching { mediaPlayer?.start() }
    }

    fun pause() {
        runCatching {
            val player = mediaPlayer ?: return
            if (player.isPlaying) player.pause()
        }
    }

    fun seekTo(positionMs: Long) {
        runCatching { mediaPlayer?.seekTo(positionMs.toInt().coerceAtLeast(0)) }
    }

    fun setLooping(looping: Boolean) {
        runCatching { mediaPlayer?.isLooping = looping }
    }

    fun setSpeed(speed: Float) {
        runCatching {
            val player = mediaPlayer ?: return
            val params = player.playbackParams
            params.speed = speed
            player.playbackParams = params
        }
    }

    fun currentPositionMs(): Long {
        return runCatching { mediaPlayer?.currentPosition?.toLong() ?: 0L }.getOrDefault(0L)
    }

    fun isPlaying(): Boolean {
        return runCatching { mediaPlayer?.isPlaying == true }.getOrDefault(false)
    }

    fun release() {
        runCatching {
            mediaPlayer?.let { player ->
                if (player.isPlaying) player.stop()
                player.reset()
                player.release()
            }
        }
        mediaPlayer = null
    }

    private fun extractMetadata(uri: Uri): AudioTrackMetadata {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(appContext, uri)
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val art = retriever.embeddedPicture?.let { bytes ->
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
            AudioTrackMetadata(
                title = title,
                artist = artist,
                album = album,
                durationMs = duration,
                albumArt = art
            )
        } catch (_: Exception) {
            AudioTrackMetadata(null, null, null, 0L, null)
        } finally {
            runCatching { retriever.release() }
        }
    }
}
