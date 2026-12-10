package com.lambrk.camera.worker

import android.content.Context
import androidx.work.WorkManager
import com.lambrk.camera.data.MediaStorage
import com.lambrk.camera.data.UploadProgress
import okhttp3.Call
import java.util.concurrent.ConcurrentHashMap

/**
 * Cancel uploads from the UI: one photo, or everything.
 * Tracks the in-flight OkHttp call per file so cancelling stops the transfer immediately.
 */
object UploadControl {
    const val TAG = "photo-upload"
    private val calls = ConcurrentHashMap<String, Call>()

    internal fun register(name: String, call: Call) { calls[name] = call }
    internal fun unregister(name: String) { calls.remove(name) }

    /** Cancel a single photo: it leaves the queue, and its transfer is aborted if it is running. */
    fun cancel(context: Context, name: String) {
        MediaStorage.markDequeued(context, name)
        calls.remove(name)?.cancel()
        UploadProgress.clear(name)
    }

    /** Cancel every queued and running upload. Photos stay on the phone and can be uploaded again later. */
    fun cancelAll(context: Context) {
        WorkManager.getInstance(context).cancelAllWorkByTag(TAG)
        MediaStorage.clearQueued(context)
        calls.values.forEach { it.cancel() }
        calls.keys.forEach { UploadProgress.clear(it) }
        calls.clear()
    }
}
