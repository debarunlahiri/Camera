package com.lambrk.camera.config

import com.lambrk.camera.data.MediaItem
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Which media types the app may record and upload.
 * The defaults live in [AppConfig] (edit them in code, no sync needed).
 */
data class MediaPolicy(
    val recordPhoto: Boolean = AppConfig.DEFAULT_RECORD_PHOTO,
    val recordVideo: Boolean = AppConfig.DEFAULT_RECORD_VIDEO,
    val uploadPhoto: Boolean = AppConfig.DEFAULT_UPLOAD_PHOTO,
    val uploadVideo: Boolean = AppConfig.DEFAULT_UPLOAD_VIDEO
) {
    fun canUpload(item: MediaItem) = if (item.isVideo) uploadVideo else uploadPhoto
}

/**
 * Holds the current [MediaPolicy]. It starts from the [AppConfig] defaults on every launch;
 * call [update] at runtime (e.g. with values from your server) to change it. UI follows instantly.
 */
object MediaPolicyStore {
    val policy = MutableStateFlow(MediaPolicy())

    fun update(newPolicy: MediaPolicy) {
        policy.value = newPolicy
    }
}
