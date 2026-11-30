package com.obhirup.attendease.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Copies user-picked gallery images into internal `filesDir/avatars/` storage so paths persist
 * reliably across app restarts and cache clears, and deletes replaced/removed managed files.
 */
object AvatarStorage {

    private const val AVATARS_DIR = "avatars"
    private const val MAX_AVATAR_DIMENSION_PX = 512

    fun avatarsDirectory(context: Context): File =
        File(context.applicationContext.filesDir, AVATARS_DIR)

    suspend fun persistPickedPhoto(
        context: Context,
        sourceUri: Uri,
        prefix: String,
    ): String? = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val dir = avatarsDirectory(appContext)
        if (!dir.exists() && !dir.mkdirs()) {
            return@withContext null
        }

        val decoded = decodeSampledBitmap(appContext, sourceUri, MAX_AVATAR_DIMENSION_PX)
            ?: return@withContext null

        val destFile = File(dir, "${prefix}_${System.currentTimeMillis()}_${System.nanoTime() % 10000}.jpg")
        return@withContext runCatching {
            FileOutputStream(destFile).use { out ->
                decoded.compress(Bitmap.CompressFormat.JPEG, 88, out)
                out.flush()
            }
            destFile.absolutePath
        }.getOrElse {
            destFile.delete()
            null
        }.also {
            decoded.recycle()
        }
    }

    fun deleteManagedAvatar(context: Context, imagePath: String?) {
        if (imagePath.isNullOrBlank()) return
        val dirPath = avatarsDirectory(context).absolutePath + File.separator
        if (!imagePath.startsWith(dirPath)) return
        runCatching {
            val file = File(imagePath)
            if (file.exists()) {
                file.delete()
            }
        }
    }

    fun hasValidImageFile(imagePath: String?): Boolean {
        if (imagePath.isNullOrBlank()) return false
        return runCatching { File(imagePath).exists() }.getOrDefault(false)
    }

    private fun decodeSampledBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int,
    ): Bitmap? {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        } ?: return null

        val srcWidth = boundsOptions.outWidth
        val srcHeight = boundsOptions.outHeight
        if (srcWidth <= 0 || srcHeight <= 0) return null

        var inSampleSize = 1
        while ((srcWidth / inSampleSize) > maxDimension * 2 ||
            (srcHeight / inSampleSize) > maxDimension * 2
        ) {
            inSampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
        }
        val sampled = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return null

        val maxSide = maxOf(sampled.width, sampled.height)
        if (maxSide <= maxDimension) return sampled

        val scale = maxDimension.toFloat() / maxSide.toFloat()
        val targetW = (sampled.width * scale).toInt().coerceAtLeast(1)
        val targetH = (sampled.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(sampled, targetW, targetH, true)
        if (scaled !== sampled) {
            sampled.recycle()
        }
        return scaled
    }
}
