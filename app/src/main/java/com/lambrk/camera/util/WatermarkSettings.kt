package com.lambrk.camera.util

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Builds the watermark text. The name part is dynamic: call [setUserName] with the
 * logged-in user's name (e.g. after login) and every new photo will carry it.
 */
object WatermarkSettings {
    private const val PREFS = "watermark"
    private const val KEY_NAME = "user_name"
    private const val DEFAULT_NAME = "CAMERA"

    fun userName(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_NAME, "").orEmpty()

    fun setUserName(context: Context, name: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_NAME, name.trim()).apply()
    }

    fun label(context: Context): String {
        val name = userName(context).ifBlank { DEFAULT_NAME }
        val time = SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault()).format(Date())
        return "$name  $time"
    }
}
