package com.example.audio

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

/**
 * Wraps Jetpack Media3 ExoPlayer for millisecond-accurate local audio playback and timeline scrubbing.
 */
class AudioPlaybackManager(
    context: Context,
    private val onPlaybackEnded: () -> Unit,
    private val onDurationReady: (Long) -> Unit,
    private val onError: (String) -> Unit
) {
    private val exoPlayer: ExoPlayer = ExoPlayer.Builder(context.applicationContext).build()
    private var loadedUri: String? = null

    val hasLoadedAudio: Boolean
        get() = loadedUri != null

    init {
        exoPlayer.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    val dur = exoPlayer.duration
                    if (dur > 0L) {
                        onDurationReady(dur)
                    }
                } else if (playbackState == Player.STATE_ENDED) {
                    exoPlayer.pause()
                    onPlaybackEnded()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                onError(error.localizedMessage ?: "Audio playback error")
            }
        })
    }

    fun loadAudio(uri: Uri) {
        val uriStr = uri.toString()
        if (loadedUri == uriStr) return
        loadedUri = uriStr
        exoPlayer.setMediaItem(MediaItem.fromUri(uri))
        exoPlayer.prepare()
    }

    fun clearAudio() {
        loadedUri = null
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
    }

    fun play(fromPositionMs: Long) {
        if (!hasLoadedAudio) return
        if (exoPlayer.playbackState == Player.STATE_ENDED) {
            exoPlayer.seekTo(fromPositionMs.coerceAtLeast(0L))
        } else if (kotlin.math.abs(exoPlayer.currentPosition - fromPositionMs) > 80L) {
            exoPlayer.seekTo(fromPositionMs.coerceAtLeast(0L))
        }
        exoPlayer.playWhenReady = true
        exoPlayer.play()
    }

    fun pause() {
        exoPlayer.pause()
    }

    fun seekTo(positionMs: Long) {
        if (!hasLoadedAudio) return
        val clamped = positionMs.coerceAtLeast(0L)
        exoPlayer.seekTo(clamped)
    }

    fun currentPositionMs(): Long {
        return if (hasLoadedAudio) exoPlayer.currentPosition.coerceAtLeast(0L) else 0L
    }

    fun isPlaying(): Boolean = hasLoadedAudio && exoPlayer.isPlaying

    fun release() {
        exoPlayer.release()
    }
}
