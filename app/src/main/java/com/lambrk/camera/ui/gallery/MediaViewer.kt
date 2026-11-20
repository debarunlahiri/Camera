package com.lambrk.camera.ui.gallery

import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lambrk.camera.R
import com.lambrk.camera.data.MediaItem

/** Full-screen viewer: swipe left/right between photos and videos. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaViewer(items: List<MediaItem>, startIndex: Int, onClose: () -> Unit) {
    val pagerState = rememberPagerState(initialPage = startIndex) { items.size }
    var zoomed by remember { mutableStateOf(false) }
    val offsetY = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    // Animate out first, then actually remove the dialog.
    fun close() { scope.launch { visible = false; delay(200); onClose() } }

    Dialog(
        onDismissRequest = { close() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(200)) + scaleIn(tween(220), initialScale = 0.9f),
            exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.9f)
        ) {
        // Background fades as the content is dragged down.
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = (1f - offsetY.value / 1200f).coerceIn(0.15f, 1f)))) {
          Box(
            Modifier.fillMaxSize()
                .graphicsLayer { translationY = offsetY.value }
                .pointerInput(zoomed) {
                    // Swipe down to dismiss (disabled while a photo is zoomed so panning still works).
                    if (!zoomed) detectVerticalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                if (offsetY.value > 300f) close() else offsetY.animateTo(0f)
                            }
                        },
                        onDragCancel = { scope.launch { offsetY.animateTo(0f) } }
                    ) { change, dy ->
                        change.consume()
                        scope.launch { offsetY.snapTo((offsetY.value + dy).coerceAtLeast(0f)) }
                    }
                }
          ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !zoomed,
                key = { items[it].name },
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val item = items[page]
                if (item.isVideo) VideoPage(item, isCurrent = pagerState.currentPage == page)
                else ZoomableImage(item, onZoomedChange = { if (pagerState.currentPage == page) zoomed = it })
            }

            Box(Modifier.align(Alignment.TopStart).statusBarsPadding().padding(4.dp)) {
                IconButton(onClick = { close() }) {
                    Icon(painterResource(R.drawable.ic_back), "Back", tint = Color.White)
                }
            }
            Text(
                "${pagerState.currentPage + 1} / ${items.size}",
                color = Color.White,
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 14.dp)
            )
          }
        }
        }
    }
}
