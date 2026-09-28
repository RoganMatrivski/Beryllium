package id.my.rgmtrv.beryllium.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One row per book: the last reading position (the "reading_progress" table).
 * Nothing else - no title, no cover - so the reader never needs library data.
 */
@Entity(tableName = "reading_progress")
data class ReadingProgressEntity(
    @PrimaryKey val bookId: String,
    val locatorJson: String,
    val updatedAt: Long
)
