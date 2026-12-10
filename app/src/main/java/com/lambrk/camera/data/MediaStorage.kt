package com.lambrk.camera.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** All media lives in app-private storage, so everything works fully offline. */
object MediaStorage {
    const val MAX_SELECTION = 10

    /** Bumped whenever files or upload states change so the UI refreshes. */
    val changes = MutableStateFlow(0)
    fun notifyChanged() { changes.value++ }

    private const val PREFS = "media_state"
    private const val KEY_UPLOADED = "uploaded"
    private const val KEY_QUEUED = "queued"

    fun dir(context: Context): File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, "media").apply { mkdirs() }

    fun newFile(context: Context, ext: String): File {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        return File(dir(context), "${if (ext == "mp4") "VID" else "IMG"}_$stamp.$ext")
    }

    fun list(context: Context): List<MediaItem> =
        dir(context).listFiles()
            ?.filter { it.isFile && it.extension.lowercase() in setOf("jpg", "mp4") }
            ?.sortedByDescending { it.lastModified() }
            ?.map { MediaItem(it, it.extension.lowercase() == "mp4") }
            ?: emptyList()

    fun delete(context: Context, items: Collection<MediaItem>) {
        items.forEach { it.file.delete() }
        val p = prefs(context)
        val names = items.map { it.name }.toSet()
        p.edit()
            .putStringSet(KEY_UPLOADED, uploaded(context) - names)
            .putStringSet(KEY_QUEUED, queued(context) - names)
            .apply()
        notifyChanged()
    }

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun uploaded(c: Context): Set<String> = prefs(c).getStringSet(KEY_UPLOADED, emptySet()) ?: emptySet()
    fun queued(c: Context): Set<String> = prefs(c).getStringSet(KEY_QUEUED, emptySet()) ?: emptySet()

    @Synchronized
    fun markQueued(c: Context, names: Collection<String>) {
        prefs(c).edit().putStringSet(KEY_QUEUED, queued(c) + names).apply()
        notifyChanged()
    }

    @Synchronized
    fun markDequeued(c: Context, name: String) {
        prefs(c).edit().putStringSet(KEY_QUEUED, queued(c) - name).apply()
        notifyChanged()
    }

    @Synchronized
    fun clearQueued(c: Context) {
        prefs(c).edit().putStringSet(KEY_QUEUED, emptySet()).apply()
        notifyChanged()
    }

    @Synchronized
    fun markUploaded(c: Context, name: String) {
        prefs(c).edit()
            .putStringSet(KEY_UPLOADED, uploaded(c) + name)
            .putStringSet(KEY_QUEUED, queued(c) - name)
            .apply()
        notifyChanged()
    }
}
