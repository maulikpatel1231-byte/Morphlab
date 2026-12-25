package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.core.graphics.createBitmap
import android.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import kotlin.math.max
import kotlin.math.roundToInt

object BitmapProcessor {

    private const val MAX_AI_DIMENSION = 1280

    suspend fun decodeFromUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = MAX_AI_DIMENSION
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return@runCatching null

            val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxDimension)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@runCatching null

            val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL

            val rotated = rotateByExif(decoded, orientation)
            scaleDownIfNeeded(rotated, maxDimension)
        }.getOrNull()
    }

    suspend fun decodeFromFile(
        path: String,
        maxDimension: Int = MAX_AI_DIMENSION
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(path)
            if (!file.exists()) return@runCatching null
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            FileInputStream(file).use { BitmapFactory.decodeStream(it, null, boundsOpts) }
            val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxDimension)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = FileInputStream(file).use { BitmapFactory.decodeStream(it, null, decodeOpts) }
                ?: return@runCatching null
            scaleDownIfNeeded(decoded, maxDimension)
        }.getOrNull()
    }

    suspend fun decodeFromDrawable(
        context: Context,
        @DrawableRes resId: Int,
        maxDimension: Int = MAX_AI_DIMENSION
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, resId, boundsOpts)
            val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxDimension)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeResource(context.resources, resId, decodeOpts)
                ?: return@runCatching null
            scaleDownIfNeeded(decoded, maxDimension)
        }.getOrNull()
    }

    fun buildColorMatrix(settings: BlendSettings): ColorMatrix {
        val satMatrix = ColorMatrix().apply { setSaturation(settings.saturation.coerceIn(0f, 2f)) }

        val contrastScale = (1f + settings.contrast / 100f).coerceIn(0.4f, 1.8f)
        val contrastTranslate = 128f * (1f - contrastScale)
        val exposureShift = settings.exposure * 2.1f

        val warmthFactor = (settings.warmth / 100f).coerceIn(-0.5f, 0.5f)
        val rScale = (1f + warmthFactor * 0.42f).coerceIn(0.7f, 1.35f)
        val gScale = (1f + warmthFactor * 0.08f).coerceIn(0.85f, 1.15f)
        val bScale = (1f - warmthFactor * 0.46f).coerceIn(0.65f, 1.35f)

        val toneMatrix = ColorMatrix(
            floatArrayOf(
                contrastScale * rScale, 0f, 0f, 0f, contrastTranslate + exposureShift,
                0f, contrastScale * gScale, 0f, 0f, contrastTranslate + exposureShift,
                0f, 0f, contrastScale * bScale, 0f, contrastTranslate + exposureShift,
                0f, 0f, 0f, 1f, 0f
            )
        )

        toneMatrix.preConcat(satMatrix)
        return toneMatrix
    }

    /**
     * Composites the swapped face onto the original image with real-time opacity,
     * warmth, exposure, contrast, saturation, and optional AI label badge.
     */
    fun compositeBlendedBitmap(
        original: Bitmap?,
        swapped: Bitmap,
        settings: BlendSettings,
        addAiWatermark: Boolean = false
    ): Bitmap {
        val outWidth = swapped.width
        val outHeight = swapped.height
        val output = createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val destRect = RectF(0f, 0f, outWidth.toFloat(), outHeight.toFloat())

        // Base original photo when blending below 100%
        if (original != null && settings.blendOpacity < 0.999f) {
            val basePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(original, null, destRect, basePaint)
        }

        val swapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = (settings.blendOpacity.coerceIn(0f, 1f) * 255f).roundToInt()
            colorFilter = ColorMatrixColorFilter(buildColorMatrix(settings))
        }
        canvas.drawBitmap(swapped, null, destRect, swapPaint)

        if (addAiWatermark) {
            drawAiWatermark(canvas, outWidth, outHeight)
        }

        return output
    }

    fun buildContactSheet(frames: List<Bitmap>, maxWidth: Int = 1280): Bitmap? {
        if (frames.isEmpty()) return null
        val cols = if (frames.size >= 4) 2 else frames.size
        val rows = (frames.size + cols - 1) / cols
        val cellW = (maxWidth / cols).coerceAtLeast(240)
        val firstAspect = frames.first().height.toFloat() / frames.first().width.coerceAtLeast(1)
        val cellH = (cellW * firstAspect).roundToInt().coerceIn(200, 640)
        val gap = 12

        val totalW = cols * cellW + (cols + 1) * gap
        val totalH = rows * cellH + (rows + 1) * gap
        val sheet = createBitmap(totalW, totalH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(Color.parseColor("#0A0B0F"))

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        frames.forEachIndexed { idx, frame ->
            val r = idx / cols
            val c = idx % cols
            val left = gap + c * (cellW + gap)
            val top = gap + r * (cellH + gap)
            val rect = RectF(left.toFloat(), top.toFloat(), (left + cellW).toFloat(), (top + cellH).toFloat())
            canvas.drawBitmap(frame, null, rect, paint)
        }
        return sheet
    }

    private fun drawAiWatermark(canvas: Canvas, width: Int, height: Int) {
        val text = "MorphLab AI"
        val textSize = (minOf(width, height) * 0.03f).coerceIn(18f, 34f)
        val padH = textSize * 0.65f
        val padV = textSize * 0.35f
        val margin = (minOf(width, height) * 0.03f).coerceIn(16f, 36f)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(235, 244, 245, 248)
            this.textSize = textSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val textWidth = textPaint.measureText(text)
        val rect = RectF(
            width - textWidth - padH * 2f - margin,
            height - textSize - padV * 2f - margin,
            width - margin,
            height - margin
        )
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(150, 10, 11, 15)
        }
        canvas.drawRoundRect(rect, rect.height() / 2f, rect.height() / 2f, bgPaint)

        val baseline = rect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(text, rect.left + padH, baseline, textPaint)
    }

    fun compressJpegUnderLimit(bitmap: Bitmap, maxBytes: Long = 8 * 1024 * 1024L): ByteArray {
        var quality = 92
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        while (out.size() > maxBytes && quality > 55) {
            out.reset()
            quality -= 10
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        }
        return out.toByteArray()
    }

    fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / largest.toFloat()
        val newW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val newH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        while ((width / inSampleSize) > maxDim * 2 || (height / inSampleSize) > maxDim * 2) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun rotateByExif(bitmap: Bitmap, orientation: Int): Bitmap {
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return bitmap
        }
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
