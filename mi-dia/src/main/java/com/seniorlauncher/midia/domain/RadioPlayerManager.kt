package com.seniorlauncher.midia.domain

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.seniorlauncher.midia.data.model.RadioStation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Reproductor de radio por internet muy sencillo basado en Media3 ExoPlayer.
 */
class RadioPlayerManager(context: Context) {

    private val appContext = context.applicationContext
    private var player: ExoPlayer? = null

    private val _currentStation = MutableStateFlow<RadioStation?>(null)
    val currentStation: StateFlow<RadioStation?> = _currentStation.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isBuffering = MutableStateFlow(false)
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    @OptIn(UnstableApi::class)
    private fun ensurePlayer(): ExoPlayer {
        val existing = player
        if (existing != null) return existing

        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val exo = ExoPlayer.Builder(appContext)
            .setAudioAttributes(attrs, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        exo.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                _isBuffering.value = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_ENDED || playbackState == Player.STATE_IDLE) {
                    _isPlaying.value = false
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _isPlaying.value = isPlaying
                if (isPlaying) _errorMessage.value = null
            }

            override fun onPlayerError(error: PlaybackException) {
                _isBuffering.value = false
                _isPlaying.value = false
                _errorMessage.value = "No se pudo sintonizar esta emisora ahora mismo. Prueba con otra."
            }
        })
        player = exo
        return exo
    }

    fun playStation(station: RadioStation) {
        _errorMessage.value = null
        _currentStation.value = station
        val exo = ensurePlayer()
        exo.stop()
        exo.setMediaItem(MediaItem.fromUri(station.streamUrl))
        exo.prepare()
        exo.playWhenReady = true
    }

    fun toggleStation(station: RadioStation) {
        if (_currentStation.value?.id == station.id && (_isPlaying.value || _isBuffering.value)) {
            stop()
        } else {
            playStation(station)
        }
    }

    fun stop() {
        player?.stop()
        _isPlaying.value = false
        _isBuffering.value = false
    }

    fun release() {
        player?.release()
        player = null
        _isPlaying.value = false
        _isBuffering.value = false
    }
}
