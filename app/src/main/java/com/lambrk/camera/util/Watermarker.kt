package com.lambrk.camera.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Burns a bold, repeating diagonal text watermark into a JPEG. */
object Watermarker {
    private const val MAX_SIDE = 3000

    /** [label] null = no watermark (just rotate upright and save). */
    fun apply(src: File, dest: File, label: String?) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(src.path, bounds)
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE) sample *= 2

        val decoded = BitmapFactory.decodeFile(
            src.path,
            BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: run { src.copyTo(dest, overwrite = true); return }

        val matrix = Matrix()
        when (ExifInterface(src.path).getAttributeInt(
            ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
        )) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.postRotate(90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.postRotate(270f); matrix.postScale(-1f, 1f) }
        }
        val upright = if (matrix.isIdentity) decoded else
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        val bmp = if (upright.isMutable) upright else upright.copy(Bitmap.Config.ARGB_8888, true)

        if (label != null) drawWatermark(Canvas(bmp), bmp.width, bmp.height, label)

        FileOutputStream(dest).use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        if (bmp !== decoded) decoded.recycle()
        bmp.recycle()
    }

    private fun drawWatermark(canvas: Canvas, w: Int, h: Int, label: String) {
        val textSize = min(w, h) * 0.035f
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            alpha = 80
            this.textSize = textSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        // Dark outline keeps the text readable on both bright and dark photos.
        val outline = Paint(fill).apply {
            style = Paint.Style.STROKE
            strokeWidth = textSize * 0.1f
            color = Color.BLACK
            alpha = 35
            strokeJoin = Paint.Join.ROUND
        }

        val textWidth = fill.measureText(label)
        val stepX = textWidth + textSize * 7f
        val stepY = textSize * 11f
        val reach = hypot(w.toFloat(), h.toFloat())

        canvas.save()
        canvas.rotate(-35f, w / 2f, h / 2f)
        var row = 0
        var y = h / 2f - reach
        while (y < h / 2f + reach) {
            var x = w / 2f - reach - if (row % 2 == 0) 0f else stepX / 2f
            while (x < w / 2f + reach) {
                canvas.drawText(label, x, y, outline)
                canvas.drawText(label, x, y, fill)
                x += stepX
            }
            y += stepY
            row++
        }
        canvas.restore()
    }
}
