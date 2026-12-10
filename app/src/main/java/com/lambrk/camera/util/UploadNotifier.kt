package com.lambrk.camera.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.lambrk.camera.MainActivity
import com.lambrk.camera.R

/**
 * Upload progress notification: per-file progress while photos upload
 * ("Uploading 2 of 5" / "IMG_….jpg · 45%"), then a summary with the server's OK/NG verdicts.
 */
class UploadNotifier(private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)
    private var lastIndex = -1
    private var lastPercent = -1
    private var lastPostAt = 0L

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Uploads", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Photo upload progress and inspection results"
                setShowBadge(false)
            }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    /**
     * Shows how much of the *current file* has been uploaded. [index] is 0-based; [fileFraction] is 0f..1f.
     * Throttled (Android drops notification updates faster than ~5/s), but a new file, 0% and 100% always post.
     */
    fun progress(index: Int, total: Int, fileName: String, fileFraction: Float) {
        val percent = (fileFraction * 100).toInt().coerceIn(0, 100)
        val now = SystemClock.elapsedRealtime()
        val newFile = index != lastIndex
        if (!newFile && (percent == lastPercent || (now - lastPostAt < 300 && percent < 100))) return
        lastIndex = index
        lastPercent = percent
        lastPostAt = now
        post(
            base()
                .setSmallIcon(R.drawable.ic_upload)
                .setContentTitle(if (total > 1) "Uploading ${index + 1} of $total · $percent%" else "Uploading · $percent%")
                .setContentText(fileName)
                .setSubText("$percent%")
                .setProgress(100, percent, false)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .build()
        )
    }

    fun cancel() = manager.cancel(NOTIFICATION_ID)

    /** Final summary; replaces the progress notification. */
    fun done(uploaded: Int, ng: Int, ok: Int, failed: Int, cancelled: Int = 0) {
        if (uploaded == 0 && failed == 0) {
            manager.cancel(NOTIFICATION_ID)
            return
        }
        val title = when {
            failed == 0 -> "Upload complete: $uploaded photo${if (uploaded == 1) "" else "s"}"
            uploaded == 0 -> "Upload paused: will retry automatically"
            else -> "$uploaded uploaded, $failed waiting to retry"
        }
        val text = (if (uploaded > 0) "NG $ng · OK $ok" else "$failed photo${if (failed == 1) "" else "s"} not sent yet") +
            (if (cancelled > 0) " · $cancelled cancelled" else "")
        post(
            base()
                .setSmallIcon(if (failed == 0) R.drawable.ic_check_circle else R.drawable.ic_warning)
                .setContentTitle(title)
                .setContentText(text)
                .setAutoCancel(true)
                .build()
        )
    }

    private fun base(): NotificationCompat.Builder {
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(open)
    }

    private fun post(notification: android.app.Notification) {
        val allowed = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (allowed && manager.areNotificationsEnabled()) {
            try {
                manager.notify(NOTIFICATION_ID, notification)
            } catch (_: SecurityException) { /* permission revoked mid-upload */ }
        }
    }

    companion object {
        const val CHANNEL_ID = "uploads"
        private const val NOTIFICATION_ID = 4201
    }
}
