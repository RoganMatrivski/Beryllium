package id.my.rgmtrv.beryllium.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One row per book: the last reading position (the "reading_progress" table).
 * [totalProgression] (0..1) is copied out of the locator so the library can
 * show progress without parsing JSON.
 */
@Entity(tableName = "reading_progress")
data class ReadingProgressEntity(
    @PrimaryKey val bookId: String,
    val locatorJson: String,
    val updatedAt: Long,
    val totalProgression: Double? = null
)
