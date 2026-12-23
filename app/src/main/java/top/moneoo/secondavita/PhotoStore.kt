package top.moneoo.secondavita

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import java.io.File

object PhotoStore {

    private const val MAX_DIMENSION = 1024
    private const val JPEG_QUALITY = 85
    private const val THUMB_SIZE = 400

    private val thumbCache: LruCache<String, Bitmap> by lazy {
        val maxKb = (Runtime.getRuntime().maxMemory() / 1024 / 8)
            .coerceIn(4 * 1024L, 16 * 1024L)
            .toInt()
        object : LruCache<String, Bitmap>(maxKb) {
            override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
        }
    }

    fun photoDir(context: Context): File = File(context.filesDir, "foto").apply { mkdirs() }

    fun photoFile(context: Context, id: String): File = File(photoDir(context), "$id.jpg")

    fun saveFromUri(context: Context, id: String, uri: Uri): String? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, MAX_DIMENSION)
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, opts)
        } ?: return@runCatching null

        val maxSide = maxOf(decoded.width, decoded.height)
        val finalBitmap = if (maxSide > MAX_DIMENSION) {
            val scale = MAX_DIMENSION.toFloat() / maxSide
            val w = (decoded.width * scale).toInt().coerceAtLeast(1)
            val h = (decoded.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, w, h, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else decoded

        val out = photoFile(context, id)
        out.outputStream().use { stream ->
            finalBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)
        }
        finalBitmap.recycle()
        thumbCache.remove(id)
        out.absolutePath
    }.getOrNull()

    fun thumbnailFromPath(path: String): Bitmap? {
        val file = File(path)
        if (!file.exists()) return null
        val id = file.nameWithoutExtension
        thumbCache.get(id)?.let { return it }
        return decodeThumbnail(file)?.also { thumbCache.put(id, it) }
    }

    fun loadForDetailFromPath(path: String): Bitmap? {
        val file = File(path)
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, MAX_DIMENSION)
        }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    fun delete(context: Context, id: String) {
        photoFile(context, id).delete()
        thumbCache.remove(id)
    }

    fun clearCache() {
        thumbCache.evictAll()
    }

    private fun decodeThumbnail(file: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, THUMB_SIZE)
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
        val maxSide = maxOf(decoded.width, decoded.height)
        return if (maxSide > THUMB_SIZE) {
            val scale = THUMB_SIZE.toFloat() / maxSide
            val w = (decoded.width * scale).toInt().coerceAtLeast(1)
            val h = (decoded.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, w, h, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else decoded
    }

    private fun computeSampleSize(width: Int, height: Int, target: Int): Int {
        var sample = 1
        var w = width
        var h = height
        while (w / 2 >= target && h / 2 >= target) {
            w /= 2
            h /= 2
            sample *= 2
        }
        return sample
    }
}