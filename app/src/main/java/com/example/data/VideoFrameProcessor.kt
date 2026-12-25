package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object VideoFrameProcessor {

    suspend fun inspectVideo(context: Context, uri: Uri): VideoMetadata? =
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val durationMs = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_DURATION
                )?.toLongOrNull() ?: 0L
                val width = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH
                )?.toIntOrNull() ?: 0
                val height = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT
                )?.toIntOrNull() ?: 0
                val fps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    val frameCount = retriever.extractMetadata(
                        MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT
                    )?.toFloatOrNull()
                    if (frameCount != null && durationMs > 0L) {
                        (frameCount / (durationMs / 1000f)).coerceIn(1f, 120f)
                    } else {
                        30f
                    }
                } else {
                    30f
                }
                VideoMetadata(durationMs, width, height, fps)
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }

    suspend fun extractFrameAt(
        context: Context,
        uri: Uri,
        timestampMs: Long,
        maxDimension: Int = 960
    ): Bitmap? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val raw = retriever.getFrameAtTime(
                timestampMs * 1000L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            ) ?: retriever.getFrameAtTime(
                timestampMs * 1000L,
                MediaMetadataRetriever.OPTION_CLOSEST
            ) ?: return@withContext null
            BitmapProcessor.scaleDownIfNeeded(raw, maxDimension)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun extractKeyframes(
        context: Context,
        uri: Uri,
        count: Int = 4,
        maxDimension: Int = 960
    ): List<VideoFrameSlot> = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        val slots = mutableListOf<VideoFrameSlot>()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_DURATION
            )?.toLongOrNull() ?: 0L
            if (durationMs <= 0L) return@withContext emptyList()

            val safeCount = count.coerceIn(1, 6)
            val step = if (safeCount == 1) 0L else (durationMs * 0.92f).toLong() / (safeCount - 1)
            val startOffset = (durationMs * 0.04f).toLong()

            for (i in 0 until safeCount) {
                val tsMs = (startOffset + i * step).coerceIn(0L, durationMs)
                val frame = retriever.getFrameAtTime(
                    tsMs * 1000L,
                    MediaMetadataRetriever.OPTION_CLOSEST
                ) ?: retriever.getFrameAtTime(
                    tsMs * 1000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                )
                if (frame != null) {
                    val scaled = BitmapProcessor.scaleDownIfNeeded(frame, maxDimension)
                    slots.add(
                        VideoFrameSlot(
                            index = i,
                            timestampMs = tsMs,
                            originalBitmap = scaled
                        )
                    )
                }
            }
            slots
        } catch (_: Exception) {
            emptyList()
        } finally {
            runCatching { retriever.release() }
        }
    }
}
