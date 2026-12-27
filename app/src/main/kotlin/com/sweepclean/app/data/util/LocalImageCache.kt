package com.sweepclean.app.data.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lightweight, fully offline bitmap cache for local MediaStore images.
 * Uses ContentResolver.loadThumbnail on API 29+ with downsampled BitmapFactory fallback.
 */
object LocalImageCache {
    private val maxMemoryKb = (Runtime.getRuntime().maxMemory() / 1024).toInt()
    private val cacheSizeKb = (maxMemoryKb / 6).coerceIn(8 * 1024, 64 * 1024)

    private val cache = object : LruCache<String, Bitmap>(cacheSizeKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun getCached(uriString: String, targetSize: Int): Bitmap? {
        return cache.get("$uriString@$targetSize")
    }

    suspend fun loadBitmap(
        context: Context,
        uriString: String,
        targetSize: Int = 900
    ): Bitmap? {
        val key = "$uriString@$targetSize"
        cache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            val bitmap = try {
                val uri = Uri.parse(uriString)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    context.contentResolver.loadThumbnail(uri, Size(targetSize, targetSize), null)
                } else {
                    decodeSampledFromUri(context, uri, targetSize)
                }
            } catch (_: Exception) {
                try {
                    decodeSampledFromUri(context, Uri.parse(uriString), targetSize)
                } catch (_: Exception) {
                    null
                }
            }
            if (bitmap != null) {
                cache.put(key, bitmap)
            }
            bitmap
        }
    }

    private fun decodeSampledFromUri(context: Context, uri: Uri, reqSize: Int): Bitmap? {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val inSample = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, reqSize, reqSize)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = inSample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
    }

    private fun calculateInSampleSize(rawW: Int, rawH: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (rawH > reqH || rawW > reqW) {
            val halfH = rawH / 2
            val halfW = rawW / 2
            while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }
}
