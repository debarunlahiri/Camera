package com.lambrk.camera.ui.gallery

import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.lambrk.camera.R
import com.lambrk.camera.data.MediaItem
import kotlinx.coroutines.delay

/** Video page: tap anywhere to play/pause, with a seek bar and elapsed/total time. */
@Composable
fun VideoPage(item: MediaItem, isCurrent: Boolean) {
    var view by remember { mutableStateOf<VideoView?>(null) }
    var prepared by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var durationMs by remember { mutableIntStateOf(0) }
    var positionMs by remember { mutableIntStateOf(0) }
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }

    // Autoplay when this page becomes the visible one; pause when swiped away.
    LaunchedEffect(isCurrent, prepared) {
        val v = view ?: return@LaunchedEffect
        if (!prepared) return@LaunchedEffect
        if (isCurrent) { v.start(); playing = true } else { v.pause(); playing = false }
    }
    // Poll playback position for the seek bar.
    LaunchedEffect(playing, prepared) {
        while (prepared && playing) {
            view?.let { if (!dragging) positionMs = it.currentPosition }
            delay(200)
        }
    }
    DisposableEffect(Unit) { onDispose { view?.stopPlayback() } }

    fun toggle() {
        val v = view ?: return
        if (!prepared) return
        if (v.isPlaying) { v.pause(); playing = false } else { v.start(); playing = true }
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { toggle() }
    ) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    setVideoPath(item.file.path)
                    setOnPreparedListener { mp ->
                        durationMs = mp.duration
                        seekTo(1) // show first frame while paused
                        prepared = true
                    }
                    setOnCompletionListener { playing = false; positionMs = durationMs }
                    view = this
                }
            },
            modifier = Modifier.align(Alignment.Center).fillMaxSize()
        )

        if (!playing) {
            Box(
                Modifier.align(Alignment.Center).size(72.dp).clip(CircleShape).background(Color(0x99000000)),
                contentAlignment = Alignment.Center
            ) {
                Icon(painterResource(R.drawable.ic_play), "Play", Modifier.size(44.dp), tint = Color.White)
            }
        }

        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
                .background(Color(0x66000000)).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val shown = if (dragging) (dragValue * durationMs).toInt() else positionMs
            Text(format(shown), color = Color.White)
            Slider(
                value = if (durationMs > 0) (if (dragging) dragValue else positionMs.toFloat() / durationMs) else 0f,
                onValueChange = { dragging = true; dragValue = it },
                onValueChangeFinished = {
                    view?.seekTo((dragValue * durationMs).toInt())
                    positionMs = (dragValue * durationMs).toInt()
                    dragging = false
                },
                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White),
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
            )
            Text(format(durationMs), color = Color.White)
        }
    }
}

private fun format(ms: Int): String {
    val total = ms / 1000
    return "%d:%02d".format(total / 60, total % 60)
}
