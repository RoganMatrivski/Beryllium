package id.my.rgmtrv.beryllium.storage

import android.content.Context
import id.my.rgmtrv.beryllium.core.BerylliumCore
import id.my.rgmtrv.beryllium.core.ObjectMeta
import id.my.rgmtrv.beryllium.core.fingerprint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Local copies of remote EPUBs, named by core's fingerprint (etag, or size +
 * mtime), so a changed remote file gets a fresh download. Lives in cacheDir:
 * the OS may clear it, which just means downloading again.
 */
object RemoteBookCache {

    suspend fun download(context: Context, core: BerylliumCore, meta: ObjectMeta): File {
        val dir = File(context.cacheDir, "remote").apply { mkdirs() }
        val file = File(dir, "${fingerprint(meta)}.epub")
        if (file.length() > 0) return file

        // shortcut: getBook buffers the whole EPUB in memory, switch to a streamed write if large books OOM
        val bytes = core.getBook(meta.path)
        withContext(Dispatchers.IO) {
            // Write then rename, so a half-written file never looks cached.
            val tmp = File(dir, "${file.name}.part")
            tmp.writeBytes(bytes)
            if (!tmp.renameTo(file)) error("Could not save ${meta.path}")
        }
        return file
    }
}
