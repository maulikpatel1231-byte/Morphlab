package com.example.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class SwapRepository(
    private val context: Context,
    private val dao: SwapHistoryDao
) {
    private val swapsDir: File
        get() = File(context.filesDir, "swaps").apply { if (!exists()) mkdirs() }

    private val exportsDir: File
        get() = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }

    val allSwaps: Flow<List<SwapHistoryEntity>> = dao.observeAll()

    fun observeByType(type: SwapMediaType): Flow<List<SwapHistoryEntity>> =
        dao.observeByType(type.name)

    suspend fun getSwapById(id: Long): SwapHistoryEntity? = dao.getById(id)

    suspend fun saveSwapRecord(
        title: String,
        mediaType: SwapMediaType,
        sourceBitmap: Bitmap,
        originalBitmap: Bitmap,
        resultBitmap: Bitmap,
        fidelity: SwapFidelity,
        blendPreset: BlendPreset,
        compatibilityScore: Int
    ): SwapHistoryEntity = withContext(Dispatchers.IO) {
        val stamp = System.currentTimeMillis()
        val srcFile = File(swapsDir, "src_$stamp.jpg")
        val origFile = File(swapsDir, "orig_$stamp.jpg")
        val resFile = File(swapsDir, "res_$stamp.jpg")

        writeJpeg(sourceBitmap, srcFile, 88)
        writeJpeg(originalBitmap, origFile, 90)
        writeJpeg(resultBitmap, resFile, 94)

        val entity = SwapHistoryEntity(
            title = title,
            mediaType = mediaType.name,
            originalPath = origFile.absolutePath,
            resultPath = resFile.absolutePath,
            sourcePath = srcFile.absolutePath,
            fidelity = fidelity.label,
            blendPreset = blendPreset.label,
            compatibilityScore = compatibilityScore,
            createdAt = stamp
        )
        val id = dao.insert(entity)
        entity.copy(id = id)
    }

    suspend fun deleteSwap(entity: SwapHistoryEntity) = withContext(Dispatchers.IO) {
        runCatching { File(entity.sourcePath).delete() }
        runCatching { File(entity.originalPath).delete() }
        runCatching { File(entity.resultPath).delete() }
        dao.deleteById(entity.id)
    }

    /**
     * Saves high-res JPEG to Pictures/MorphLab using scoped MediaStore (zero broad permissions).
     */
    suspend fun exportToDeviceGallery(
        bitmap: Bitmap,
        fileNamePrefix: String = "MorphLab"
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = "${fileNamePrefix}_${System.currentTimeMillis()}.jpg"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/MorphLab"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create MediaStore gallery entry.")

            resolver.openOutputStream(uri)?.use { stream ->
                val ok = bitmap.compress(Bitmap.CompressFormat.JPEG, 95, stream)
                if (!ok) throw IllegalStateException("Failed to compress JPEG export.")
            } ?: throw IllegalStateException("Could not open gallery output stream.")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        }
    }

    suspend fun createShareIntent(bitmap: Bitmap, title: String = "MorphLab Face Swap"): Intent? =
        withContext(Dispatchers.IO) {
            runCatching {
                val exportFile = File(exportsDir, "share_${System.currentTimeMillis()}.jpg")
                writeJpeg(bitmap, exportFile, 94)
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    exportFile
                )
                Intent(Intent.ACTION_SEND).apply {
                    type = "image/jpeg"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, title)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }.getOrNull()
        }

    private fun writeJpeg(bitmap: Bitmap, file: File, quality: Int) {
        FileOutputStream(file).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
        }
    }
}
