package id.my.rgmtrv.beryllium.storage

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document

/** An EPUB found under a folder profile's tree. */
data class FolderFile(val documentId: String, val name: String, val size: Long, val lastModified: Long)

/** Library id of a folder file: one row per file, like remoteBookId. */
fun folderBookId(profileId: Long, documentId: String) = "folder:$profileId:$documentId"

/** Change key for planSync: a file is re-read when its size or modified time changes. */
fun folderFingerprint(size: Long, lastModified: Long) = "$size:$lastModified"

/** Some providers report EPUBs as octet-stream, so the name counts too. */
fun isEpub(name: String, mime: String?) =
    name.endsWith(".epub", ignoreCase = true) || mime == "application/epub+zip"

object FolderScanner {
    private val COLUMNS = arrayOf(
        Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE,
        Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED
    )

    /**
     * Every EPUB under [tree], subfolders included: one query per directory, which is far
     * quicker than DocumentFile. Throws SecurityException if the folder grant was revoked.
     */
    fun list(resolver: ContentResolver, tree: Uri): List<FolderFile> {
        val found = mutableListOf<FolderFile>()
        val dirs = ArrayDeque(listOf(DocumentsContract.getTreeDocumentId(tree)))
        while (dirs.isNotEmpty()) {
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, dirs.removeFirst())
            resolver.query(children, COLUMNS, null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0)
                    val name = c.getString(1).orEmpty()
                    val mime = c.getString(2)
                    when {
                        mime == Document.MIME_TYPE_DIR -> dirs += id
                        isEpub(name, mime) -> found += FolderFile(id, name, c.getLong(3), c.getLong(4))
                    }
                }
            }
        }
        return found
    }

    /** Short label for a picked tree, e.g. "primary:Download/Books" -> "Books". */
    fun displayName(tree: Uri): String =
        DocumentsContract.getTreeDocumentId(tree).substringAfterLast(':').substringAfterLast('/').ifBlank { "Folder" }
}
