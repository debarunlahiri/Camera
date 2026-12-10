package com.lambrk.camera.config

object AppConfig {
    // Default backend address (camera-backend Django server). Can be changed in Settings → Server.
    const val DEFAULT_SERVER_URL = "http://192.168.0.135:8000"
    // Account the images are filed under on the backend (sent as X-Account-Id).
    const val ACCOUNT_ID = "9205225428"
    private const val UPLOAD_PATH = "/api/upload/"

    /** Full upload endpoint (multipart/form-data, field "file"), built from the Settings server address. */
    fun uploadUrl(): String {
        val base = com.lambrk.camera.data.AppSettings.state.value.serverUrl.trim().ifEmpty { DEFAULT_SERVER_URL }
        return base.trimEnd('/') + UPLOAD_PATH
    }

    // Media rules, set here in code. They can also be changed at runtime (e.g. from a server config or the
    // logged-in user's plan) with MediaPolicyStore.update(MediaPolicy(...)).
    const val DEFAULT_RECORD_PHOTO = true
    const val DEFAULT_RECORD_VIDEO = false   // video recording not supported for now
    const val DEFAULT_UPLOAD_PHOTO = true
    const val DEFAULT_UPLOAD_VIDEO = false   // video upload not supported for now
}
