package com.lambrk.camera.ui.gallery

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.lambrk.camera.data.MediaItem
import com.lambrk.camera.util.Thumbnails

/** Shows a photo, or the first frame of a video, loaded off the main thread. */
@Composable
fun MediaImage(
    item: MediaItem,
    maxSide: Int,
    contentScale: ContentScale,
    modifier: Modifier = Modifier
) {
    var image by remember(item.name) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(item.name, maxSide) {
        image = Thumbnails.load(item.file, item.isVideo, maxSide)?.asImageBitmap()
    }
    image?.let { Image(it, contentDescription = null, contentScale = contentScale, modifier = modifier) }
}
