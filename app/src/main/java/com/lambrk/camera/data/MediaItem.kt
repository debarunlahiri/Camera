package com.lambrk.camera.data

import java.io.File

data class MediaItem(val file: File, val isVideo: Boolean) {
    val name: String get() = file.name
}
