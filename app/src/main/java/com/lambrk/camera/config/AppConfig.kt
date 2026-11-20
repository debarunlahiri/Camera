package com.lambrk.camera.config

object AppConfig {
    // Replace with your real upload endpoint (multipart/form-data, field "file").
    // Editing this file does not need a Gradle sync.
    const val UPLOAD_URL = "https://example.com/api/upload"

    // Media rules, set here in code. They can also be changed at runtime (e.g. from a server config or the
    // logged-in user's plan) with MediaPolicyStore.update(MediaPolicy(...)).
    const val DEFAULT_RECORD_PHOTO = true
    const val DEFAULT_RECORD_VIDEO = false   // video recording not supported for now
    const val DEFAULT_UPLOAD_PHOTO = true
    const val DEFAULT_UPLOAD_VIDEO = false   // video upload not supported for now
}
