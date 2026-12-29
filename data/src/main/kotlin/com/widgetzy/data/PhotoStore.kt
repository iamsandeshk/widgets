package com.widgetzy.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Keeps its own reduced copies, because access to a picked photo ends when the phone restarts. */
class PhotoStore(private val context: Context) {
    private val folder = File(context.filesDir, "photos")

    suspend fun import(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val bitmap = decode(uri) ?: return@withContext null
            folder.mkdirs()
            val name = "${UUID.randomUUID()}.jpg"
            File(folder, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            name
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    private fun decode(uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val scale = SIDE.toFloat() / max(info.size.width, info.size.height)
                if (scale < 1) {
                    decoder.setTargetSize(max(1, (info.size.width * scale).toInt()), max(1, (info.size.height * scale).toInt()))
                }
            }
        }
        val resolver = context.contentResolver
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        options.inSampleSize = sample(options, SIDE)
        options.inJustDecodeBounds = false
        val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        val turn = when (resolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 0) }) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(turn) }, true)
    }

    fun load(name: String, side: Int): Bitmap? {
        val path = File(folder, name).path
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, options)
        if (options.outWidth <= 0) return null
        options.inSampleSize = sample(options, side)
        options.inJustDecodeBounds = false
        return BitmapFactory.decodeFile(path, options)
    }

    /** Deletes copies no widget uses, sparing ones just imported on an open setup screen. */
    fun clean(used: Set<String>) {
        val cutoff = System.currentTimeMillis() - 24 * 3600_000L
        folder.listFiles()?.filter { it.name !in used && it.lastModified() < cutoff }?.forEach { it.delete() }
    }

    private fun sample(options: BitmapFactory.Options, side: Int): Int {
        var sample = 1
        while (max(options.outWidth, options.outHeight) / (sample * 2) >= side) sample *= 2
        return sample
    }

    private companion object {
        const val SIDE = 1440
    }
}
