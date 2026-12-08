package id.my.rgmtrv.beryllium.storage

import android.content.Context
import id.my.rgmtrv.beryllium.core.BerylliumCore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Local copies of remote EPUBs, named by the library row's fingerprint (core's
 * etag or size+mtime key), so a changed remote file gets a fresh download.
 * Lives in cacheDir: the OS may clear it, which just means downloading again.
 */
object RemoteBookCache {

    fun file(context: Context, cacheKey: String): File =
        File(File(context.cacheDir, "remote"), "$cacheKey.epub")

    suspend fun download(context: Context, core: BerylliumCore, path: String, cacheKey: String): File {
        val file = file(context, cacheKey)
        if (file.length() > 0) return file
        file.parentFile?.mkdirs()

        // shortcut: getBook buffers the whole EPUB in memory, switch to a streamed write if large books OOM
        val bytes = core.getBook(path)
        withContext(Dispatchers.IO) {
            // Write then rename, so a half-written file never looks cached.
            val tmp = File(file.parentFile, "${file.name}.part")
            tmp.writeBytes(bytes)
            if (!tmp.renameTo(file)) error("Could not save $path")
        }
        return file
    }
}
