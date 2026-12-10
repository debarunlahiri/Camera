package com.lambrk.camera.worker

import android.content.Context
import com.lambrk.camera.config.AppConfig
import com.lambrk.camera.config.MediaPolicyStore
import com.lambrk.camera.data.AppSettings
import com.lambrk.camera.data.InspectionResults
import com.lambrk.camera.data.MediaItem
import com.lambrk.camera.data.MediaStorage
import com.lambrk.camera.data.UploadProgress
import com.lambrk.camera.util.NetworkChecker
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
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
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
        var anyFailed = false
        for (name in names) {
            val file = File(MediaStorage.dir(applicationContext), name)
            if (!file.exists() || name in MediaStorage.uploaded(applicationContext)) continue
            val item = MediaItem(file, file.extension.equals("mp4", true))
            if (!MediaPolicyStore.policy.value.canUpload(item)) {
                MediaStorage.markDequeued(applicationContext, name) // type not allowed (anymore)
                continue
            }
            try {
                upload(file)
                // Uploaded successfully: automatically remove the local copy from the phone.
                MediaStorage.delete(applicationContext, listOf(item))
            } catch (e: IOException) {
                anyFailed = true
            }
        }
        if (anyFailed) Result.retry() else Result.success()
    }

    private fun upload(file: File) {
        val boundary = "----cam${UUID.randomUUID()}"
        val mime = if (file.extension.equals("mp4", true)) "video/mp4" else "image/jpeg"
        val conn = URL(AppConfig.uploadUrl()).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 15_000
            conn.readTimeout = 60_000
            conn.setChunkedStreamingMode(64 * 1024)
            conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("X-Account-Id", AppConfig.ACCOUNT_ID)
            conn.outputStream.use { out ->
                out.write(
                    ("--$boundary\r\nContent-Disposition: form-data; name=\"account_id\"\r\n\r\n" +
                        "${AppConfig.ACCOUNT_ID}\r\n").toByteArray()
                )
                out.write(
                    ("--$boundary\r\nContent-Disposition: form-data; name=\"file\"; " +
                        "filename=\"${file.name}\"\r\nContent-Type: $mime\r\n\r\n").toByteArray()
                )
                val total = file.length().coerceAtLeast(1L)
                var sent = 0L
                var lastPercent = -1
                UploadProgress.set(file.name, 0f)
                file.inputStream().use { input ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        sent += n
                        val percent = (sent * 100 / total).toInt()
                        if (percent != lastPercent) { // avoid flooding the UI with updates
                            lastPercent = percent
                            UploadProgress.set(file.name, sent.toFloat() / total)
                        }
                    }
                }
                out.write("\r\n--$boundary--\r\n".toByteArray())
            }
            if (conn.responseCode !in 200..299) throw IOException("HTTP ${conn.responseCode}")
            // Backend replies with the panel inspection verdict (OK / NG) for this photo.
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            InspectionResults.recordResponse(applicationContext, body)
        } finally {
            UploadProgress.clear(file.name)
            conn.disconnect()
        }
    }

    companion object {
        private const val KEY_NAMES = "names"

        fun enqueue(context: Context, names: List<String>) {
            MediaStorage.markQueued(context, names)
            val request = OneTimeWorkRequestBuilder<UploadWorker>()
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
