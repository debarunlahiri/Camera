package com.lambrk.camera.worker

import android.content.Context
import com.lambrk.camera.config.AppConfig
import com.lambrk.camera.config.MediaPolicyStore
import com.lambrk.camera.data.AppSettings
import com.lambrk.camera.data.InspectionResult
import com.lambrk.camera.data.InspectionResults
import com.lambrk.camera.data.MediaItem
import com.lambrk.camera.data.MediaStorage
import com.lambrk.camera.data.UploadProgress
import com.lambrk.camera.util.ApiClient
import com.lambrk.camera.util.NetworkChecker
import com.lambrk.camera.util.UploadNotifier
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okio.Buffer
import okio.BufferedSink
import okio.ForwardingSink
import okio.buffer
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Uploads queued files. WorkManager only runs it once the network is available,
 * so items captured offline are sent automatically when the device reconnects.
 */
class UploadWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val names = inputData.getStringArray(KEY_NAMES) ?: return@withContext Result.success()
        // Pre-flight: don't start (and don't burn attempts) unless Wi-Fi rule and server are OK.
        val readiness = NetworkChecker.readiness(applicationContext)
        if (!readiness.canUploadNow) return@withContext Result.retry()
        // Collect what actually needs sending, so the notification can show "n of total".
        val pending = names.mapNotNull { name ->
            val file = File(MediaStorage.dir(applicationContext), name)
            if (!file.exists() || name in MediaStorage.uploaded(applicationContext)) return@mapNotNull null
            if (name !in MediaStorage.queued(applicationContext)) return@mapNotNull null // cancelled by the user
            val item = MediaItem(file, file.extension.equals("mp4", true))
            if (!MediaPolicyStore.policy.value.canUpload(item)) {
                MediaStorage.markDequeued(applicationContext, name) // type not allowed (anymore)
                return@mapNotNull null
            }
            item
        }
        if (pending.isEmpty()) return@withContext Result.success()

        val notifier = UploadNotifier(applicationContext)
        var uploaded = 0; var ng = 0; var ok = 0; var failed = 0; var cancelled = 0
        for ((index, item) in pending.withIndex()) {
            if (isStopped) break                                   // "Cancel all"
            if (item.name !in MediaStorage.queued(applicationContext)) { cancelled++; continue } // cancelled while waiting
            notifier.progress(index, pending.size, item.name, 0f)
            try {
                val results = upload(item.file) { fraction ->
                    notifier.progress(index, pending.size, item.name, fraction)
                }
                uploaded++
                ng += results.count { it.isNg }
                ok += results.count { !it.isNg }
                // Uploaded successfully: automatically remove the local copy from the phone.
                MediaStorage.delete(applicationContext, listOf(item))
            } catch (e: IOException) {
                // Cancelled by the user (single photo or all) -> not a failure, don't retry it.
                if (isStopped || item.name !in MediaStorage.queued(applicationContext)) cancelled++ else failed++
            }
        }
        if (isStopped) { notifier.cancel(); return@withContext Result.success() }
        notifier.done(uploaded, ng, ok, failed, cancelled)
        if (failed > 0) Result.retry() else Result.success()
    }

    private fun upload(file: File, onProgress: (Float) -> Unit): List<InspectionResult> {
        val mime = if (file.extension.equals("mp4", true)) "video/mp4" else "image/jpeg"
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("account_id", AppConfig.ACCOUNT_ID)
            .addFormDataPart("file", file.name, file.asRequestBody(mime.toMediaType()))
            .build()

        var lastPercent = -1
        val body = ProgressRequestBody(multipart) { sent, total ->
            val percent = (sent * 100 / total).toInt()
            if (percent != lastPercent) { // avoid flooding the UI with updates
                lastPercent = percent
                UploadProgress.set(file.name, sent.toFloat() / total) // gallery thumbnail
                onProgress(sent.toFloat() / total)                    // notification
            }
        }
        val request = Request.Builder()
            .url(AppConfig.uploadUrl())
            .header("Accept", "application/json")
            .header("X-Account-Id", AppConfig.ACCOUNT_ID)
            .post(body)
            .build()

        UploadProgress.set(file.name, 0f)
        return try {
            // Goes through ApiClient, so debug builds show this call in Chucker.
            val call = ApiClient.get(applicationContext).newCall(request)
            UploadControl.register(file.name, call)               // lets the UI cancel this transfer
            call.execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                // Backend replies with the panel inspection verdict (OK / NG) for this photo.
                InspectionResults.recordResponse(applicationContext, response.body.string())
            }
        } finally {
            UploadControl.unregister(file.name)
            UploadProgress.clear(file.name)
        }
    }

    /**
     * Reports bytes written to the network. One-shot so it is written exactly once
     * (Chucker skips logging one-shot request bodies instead of reading the photo a second time).
     */
    private class ProgressRequestBody(
        private val delegate: RequestBody,
        private val onProgress: (sent: Long, total: Long) -> Unit
    ) : RequestBody() {
        override fun contentType() = delegate.contentType()
        override fun contentLength() = delegate.contentLength()
        override fun isOneShot() = true

        override fun writeTo(sink: BufferedSink) {
            val total = contentLength().coerceAtLeast(1L)
            val counting = object : ForwardingSink(sink) {
                var sent = 0L
                override fun write(source: Buffer, byteCount: Long) {
                    super.write(source, byteCount)
                    sent += byteCount
                    onProgress(sent, total)
                }
            }.buffer()
            delegate.writeTo(counting)
            counting.flush()
        }
    }

    companion object {
        private const val KEY_NAMES = "names"

        /** Queues photos; large sets are split into batches of [MediaStorage.MAX_SELECTION]. */
        fun enqueue(context: Context, names: List<String>) {
            if (names.isEmpty()) return
            MediaStorage.markQueued(context, names)
            names.chunked(MediaStorage.MAX_SELECTION).forEach { batch -> enqueueBatch(context, batch) }
        }

        private fun enqueueBatch(context: Context, names: List<String>) {
            val request = OneTimeWorkRequestBuilder<UploadWorker>()
                .addTag(UploadControl.TAG)
                .setInputData(workDataOf(KEY_NAMES to names.toTypedArray()))
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(
                        if (AppSettings.state.value.uploadWifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
                    ).build()
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueue(request)
        }
    }
}
