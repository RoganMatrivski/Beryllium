package id.my.rgmtrv.beryllium.reader

import id.my.rgmtrv.beryllium.data.ReadingProgressDao
import id.my.rgmtrv.beryllium.data.ReadingProgressEntity
import org.json.JSONObject
import org.readium.r2.shared.publication.Locator

/**
 * The reader's only gateway to saved positions: two functions, no book
 * metadata involved. Lives here (not in data/) because it converts Readium's
 * Locator to/from JSON - that's reader knowledge, not database knowledge.
 *
 * Locator isn't a kotlinx.serialization class; Readium gives it its own
 * toJSON() / Locator.fromJSON(), using Android's built-in org.json.
 */
class ReadingProgressStore(private val dao: ReadingProgressDao) {

    suspend fun getLocator(bookId: String): Locator? {
        val raw = dao.get(bookId)?.locatorJson ?: return null
        return try {
            Locator.fromJSON(JSONObject(raw))
        } catch (e: Exception) {
            // Corrupt or old-format row: treat as "no saved position" instead of crashing.
            null
        }
    }

    suspend fun saveLocator(bookId: String, locator: Locator) {
        dao.save(
            ReadingProgressEntity(
                bookId = bookId,
                locatorJson = locator.toJSON().toString(),
                updatedAt = System.currentTimeMillis(),
                totalProgression = locator.locations.totalProgression
            )
        )
    }
}
