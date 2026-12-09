package id.my.rgmtrv.beryllium.storage

import android.content.Context
import id.my.rgmtrv.beryllium.core.BerylliumCore
import id.my.rgmtrv.beryllium.data.BookEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import okhttp3.Request
import okhttp3.coroutines.executeAsync

/**
 * Local copies of remote EPUBs, named by the library row's fingerprint (core's
 * etag or size+mtime key), so a changed remote file gets a fresh download.
 * Lives in cacheDir: the OS may clear it, which just means downloading again.
 */
object RemoteBookCache {

    fun file(context: Context, cacheKey: String): File =
        File(File(context.cacheDir, "remote"), "$cacheKey.epub")

    fun file(context: Context, book: BookEntity): File = file(context, cacheKey(book))

    fun cacheKey(book: BookEntity): String = book.fingerprint ?: book.id.hashCode().toString()

    /** [onProgress] gets bytes done and the total, or -1 while the size is unknown. */
    suspend fun download(
        context: Context,
        core: BerylliumCore,
        path: String,
        cacheKey: String,
        onProgress: suspend (done: Long, total: Long) -> Unit = { _, _ -> }
    ): File {
        val file = file(context, cacheKey)
        if (file.length() > 0) return file
        file.parentFile?.mkdirs()
        // Write then rename, so a half-written file never looks cached.
        val tmp = File(file.parentFile, "${file.name}.part")

        // B2 and S3 put the auth in a presigned URL's query, so it streams to disk with progress.
        // WebDAV can't presign, so it reads through the core in pieces.
        val url = try {
            core.getPresignedRead(path, 3600u)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        try {
            if (url != null) stream(url, tmp, onProgress) else readInPieces(core, path, tmp, onProgress)
        } catch (e: Throwable) {
            tmp.delete() // a cancelled or failed download shouldn't sit in the cache
            throw e
        }
        if (!tmp.renameTo(file)) error("Could not save $path")
        return file
    }

    /** Each piece crosses the Rust bridge as one array, so this bounds memory per book. */
    private const val PIECE = 4L * 1024 * 1024

    private suspend fun readInPieces(core: BerylliumCore, path: String, to: File, onProgress: suspend (Long, Long) -> Unit) {
        val total = core.stat(path).size.toLong()
        var done = 0L
        onProgress(done, total)
        withContext(Dispatchers.IO) {
            to.outputStream().use { out ->
                while (done < total) {
                    ensureActive()
                    // OpenDAL rejects a range past the end, so the last piece is trimmed.
                    val len = minOf(PIECE, total - done)
                    val piece = core.readRange(path, done.toULong(), len.toULong())
                    when {
                        piece.isEmpty() -> error("Download of $path ended early")
                        // A server that ignores Range sends the whole file; fine only from the start.
                        piece.size > len && !(done == 0L && piece.size.toLong() == total) ->
                            error("Server ignored the byte range for $path")
                    }
                    out.write(piece)
                    done += piece.size
                    onProgress(done, total)
                }
            }
        }
    }

    private suspend fun stream(url: String, to: File, onProgress: suspend (Long, Long) -> Unit) {
        Http.client.newCall(Request.Builder().url(url).build()).executeAsync().use { resp ->
            if (!resp.isSuccessful) error("Download failed: HTTP ${resp.code}")
            val total = resp.body.contentLength()
            var done = 0L
            onProgress(done, total)
            withContext(Dispatchers.IO) {
                resp.body.byteStream().use { input ->
                    to.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            ensureActive()
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            onProgress(done, total)
                        }
                    }
                }
            }
        }
    }
}
