package com.lambrk.camera.data

import kotlinx.coroutines.flow.MutableStateFlow

/** Live upload progress (0f..1f) per file name, updated by the upload worker and shown in the gallery. */
object UploadProgress {
    val state = MutableStateFlow<Map<String, Float>>(emptyMap())

    fun set(name: String, fraction: Float) { state.value = state.value + (name to fraction) }
    fun clear(name: String) { state.value = state.value - name }
}
