package com.hadiaman.callsum.ui.detail

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.hadiaman.callsum.R
import com.hadiaman.callsum.ui.util.Formatters
import kotlinx.coroutines.delay
import java.io.File

/** Compose-friendly wrapper around ExoPlayer for one local recording. */
@Stable
class AudioPlayerState(context: Context, path: String, knownDurationMs: Long?) {
    private val player = ExoPlayer.Builder(context).build().apply {
        setMediaItem(MediaItem.fromUri(Uri.fromFile(File(path))))
        prepare()
    }

    var isPlaying by mutableStateOf(false)
        private set
    var positionMs by mutableLongStateOf(0L)
        private set
    var durationMs by mutableLongStateOf(knownDurationMs ?: 0L)
        private set

    /** True once playback has started, so the transcript only highlights lines after the user pressed play. */
    var hasStarted by mutableStateOf(false)
        private set

    init {
        player.addListener(
            object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                    if (playing) hasStarted = true
                }

                override fun onPlaybackStateChanged(state: Int) {
                    if (player.duration > 0) durationMs = player.duration
                    if (state == Player.STATE_ENDED) {
                        player.pause()
                        player.seekTo(0)
                        positionMs = 0
                    }
                }
            },
        )
    }

    fun toggle() = if (player.isPlaying) player.pause() else player.play()

    fun seekTo(ms: Long, play: Boolean = false) {
        player.seekTo(ms)
        positionMs = ms
        if (play) player.play()
    }

    fun pause() = player.pause()

    internal fun syncPosition() {
        positionMs = player.currentPosition
    }

    fun release() = player.release()
}

@Composable
fun rememberAudioPlayer(path: String, knownDurationMs: Long?): AudioPlayerState {
    val context = LocalContext.current
    val state = remember(path) { AudioPlayerState(context.applicationContext, path, knownDurationMs) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(state, lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) state.pause() }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            state.release()
        }
    }
    LaunchedEffect(state, state.isPlaying) {
        while (state.isPlaying) {
            state.syncPosition()
            delay(200)
        }
    }
    return state
}

@Composable
fun AudioPlayerCard(state: AudioPlayerState, modifier: Modifier = Modifier) {
    var dragging by remember { mutableStateOf(false) }
    val slider = remember { SliderState() }
    val duration = state.durationMs.coerceAtLeast(1)
    LaunchedEffect(state.positionMs, duration, dragging) {
        if (!dragging) slider.value = (state.positionMs.toFloat() / duration).coerceIn(0f, 1f)
    }
    val position = if (dragging) (slider.value * duration).toLong() else state.positionMs

    OutlinedCard(modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilledIconButton(onClick = state::toggle) {
                Icon(
                    if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(if (state.isPlaying) R.string.pause else R.string.play),
                )
            }
            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                Slider(
                    state = slider,
                    onValueChange = {
                        dragging = true
                        slider.value = it
                    },
                    onValueChangeFinished = {
                        state.seekTo((slider.value * duration).toLong())
                        dragging = false
                    },
                )
                Row(Modifier.padding(horizontal = 4.dp)) {
                    Text(Formatters.duration(position), style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.weight(1f))
                    Text(Formatters.duration(state.durationMs), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

