package com.lambrk.camera.data

import android.content.Context
import com.lambrk.camera.config.AppConfig
import kotlinx.coroutines.flow.MutableStateFlow

data class Settings(
    val watermarkEnabled: Boolean = true,
    val uploadWifiOnly: Boolean = false,
    val serverUrl: String = AppConfig.DEFAULT_SERVER_URL
)

/** User-adjustable app settings, persisted in SharedPreferences and observable from Compose. */
object AppSettings {
    private const val PREFS = "app_settings"
    val state = MutableStateFlow(Settings())

    fun init(context: Context) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        state.value = Settings(
            watermarkEnabled = p.getBoolean("watermarkEnabled", true),
            uploadWifiOnly = p.getBoolean("uploadWifiOnly", false),
            serverUrl = p.getString("serverUrl", null) ?: AppConfig.DEFAULT_SERVER_URL
        )
    }

    fun update(context: Context, change: (Settings) -> Settings) {
        val s = change(state.value)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("watermarkEnabled", s.watermarkEnabled)
            .putBoolean("uploadWifiOnly", s.uploadWifiOnly)
            .putString("serverUrl", s.serverUrl)
            .apply()
        state.value = s
    }
}
