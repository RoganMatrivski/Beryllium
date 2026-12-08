package id.my.rgmtrv.beryllium.sync

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Everything sync carries, as one JSON file in the bucket. Maps are keyed so two
 * devices' copies can be merged item by item: book identity, or annotation uid.
 */
@Serializable
data class SyncDoc(
    val version: Int = 1,
    val progress: Map<String, ProgressItem> = emptyMap(),
    val annotations: Map<String, AnnotationItem> = emptyMap(),
    val books: Map<String, BookItem> = emptyMap(),
    val settings: SettingsItem? = null
) {
    fun encode(): String = json.encodeToString(this)

    companion object {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        fun decode(text: String): SyncDoc = json.decodeFromString(text)
    }
}

@Serializable
data class ProgressItem(val locatorJson: String, val totalProgression: Double? = null, val updatedAt: Long)

@Serializable
data class AnnotationItem(
    val bookIdentity: String,
    val kind: String,
    val locatorJson: String,
    val text: String? = null,
    val note: String? = null,
    val color: String? = null,
    val chapter: String? = null,
    val progression: Double? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null
)

/** Finished mark and category names for one book. */
@Serializable
data class BookItem(val finishedAt: Long? = null, val categories: List<String> = emptyList(), val updatedAt: Long)

/** Reader settings JSON, without the device-only switches. */
@Serializable
data class SettingsItem(val json: String, val updatedAt: Long)

private fun <T> pick(a: T?, b: T?, at: (T) -> Long): T? = when {
    a == null -> b
    b == null -> a
    at(a) > at(b) -> a
    else -> b
}

private fun <T> mergeMaps(a: Map<String, T>, b: Map<String, T>, at: (T) -> Long): Map<String, T> =
    (a.keys + b.keys).associateWith { pick(a[it], b[it], at)!! }

/** Item by item, the newer updatedAt wins (ties go to [b]); items only one side has are kept. */
fun merge(a: SyncDoc, b: SyncDoc): SyncDoc = SyncDoc(
    progress = mergeMaps(a.progress, b.progress) { it.updatedAt },
    annotations = mergeMaps(a.annotations, b.annotations) { it.updatedAt },
    books = mergeMaps(a.books, b.books) { it.updatedAt },
    settings = pick(a.settings, b.settings) { it.updatedAt }
)

/** Every item stamped [now], so it wins a merge: how a restored snapshot beats newer changes. */
fun SyncDoc.bumped(now: Long): SyncDoc = copy(
    progress = progress.mapValues { it.value.copy(updatedAt = now) },
    annotations = annotations.mapValues { it.value.copy(updatedAt = now) },
    books = books.mapValues { it.value.copy(updatedAt = now) },
    settings = settings?.copy(updatedAt = now)
)
