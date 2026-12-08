package id.my.rgmtrv.beryllium.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.security.MessageDigest

/**
 * Library cover thumbnails in filesDir/covers. Files are named by a hash of the
 * book id, since ids can contain '/' and ':' (remote paths, URNs).
 */
object CoverStore {
    private const val HEIGHT = 400

    /** Saves [bitmap] as the book's cover and returns its path. */
    fun save(context: Context, bookId: String, bitmap: Bitmap): String {
        val dir = File(context.filesDir, "covers").apply { mkdirs() }
        val file = File(dir, "${sha1(bookId)}.jpg")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        return file.absolutePath
    }

    /** Decodes encoded image bytes at about thumbnail height, then saves; null if undecodable. */
    fun save(context: Context, bookId: String, bytes: ByteArray): String? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outHeight / (sample * 2) >= HEIGHT) sample *= 2
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return null
        return save(context, bookId, bitmap).also { bitmap.recycle() }
    }

    private fun sha1(s: String): String =
        MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
}
