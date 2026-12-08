package id.my.rgmtrv.beryllium.sync

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import id.my.rgmtrv.beryllium.core.BerylliumCore
import id.my.rgmtrv.beryllium.data.AnnotationEntity
import id.my.rgmtrv.beryllium.data.AnnotationKind
import id.my.rgmtrv.beryllium.data.AppDatabase
import id.my.rgmtrv.beryllium.data.BookCategoryEntity
import id.my.rgmtrv.beryllium.data.CategoryEntity
import id.my.rgmtrv.beryllium.data.ReadingProgressEntity
import id.my.rgmtrv.beryllium.reader.ReaderPreferencesStore
import id.my.rgmtrv.beryllium.reader.ReadingSettings
import id.my.rgmtrv.beryllium.storage.profileRepository
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import androidx.work.workDataOf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import id.my.rgmtrv.beryllium.core.Error as CoreError

/** Moves reading data between the local database and the sync file. */
class ReadingSync(private val db: AppDatabase, private val prefs: ReaderPreferencesStore) {

    /** This device's data as a sync document. */
    suspend fun export(): SyncDoc {
        val progress = db.readingProgressDao().all()
            // Row-id keys (an unopened copy without identity) mean nothing on another device.
            .filterNot { it.bookId.startsWith("remote:") || it.bookId.startsWith("folder:") }
            .associate { it.bookId to ProgressItem(it.locatorJson, it.totalProgression, it.updatedAt) }
        val annotations = db.annotationDao().all().associate {
            it.uid to AnnotationItem(
                it.bookIdentity, it.kind.name, it.locatorJson, it.text, it.note, it.color, it.chapter,
                it.progression, it.createdAt, it.updatedAt, it.deletedAt
            )
        }
        val names = db.categoryDao().namesByIdentity().groupBy({ it.identity }, { it.name })
        val books = db.bookDao().identified()
            .filter { it.userUpdatedAt > 0 } // never touched: nothing to say
            .groupBy { it.identity!! }
            .mapValues { (identity, rows) ->
                val newest = rows.maxBy { it.userUpdatedAt }
                BookItem(newest.finishedAt, names[identity].orEmpty().distinct().sorted(), newest.userUpdatedAt)
            }
        val (settings, settingsAt) = prefs.current()
        return SyncDoc(
            progress = progress, annotations = annotations, books = books,
            settings = if (settingsAt > 0) SettingsItem(stripDeviceOnly(settings), settingsAt) else null
        )
    }

    /** Writes every item of [doc] that is newer than this device's copy in [local]. */
    suspend fun apply(doc: SyncDoc, local: SyncDoc) {
        doc.progress.forEach { (id, p) ->
            if (p.updatedAt > (local.progress[id]?.updatedAt ?: -1)) {
                db.readingProgressDao().save(ReadingProgressEntity(id, p.locatorJson, p.updatedAt, p.totalProgression))
            }
        }
        val annotations = db.annotationDao()
        doc.annotations.forEach { (uid, a) ->
            if (a.updatedAt <= (local.annotations[uid]?.updatedAt ?: -1)) return@forEach
            val kind = runCatching { AnnotationKind.valueOf(a.kind) }.getOrNull() ?: return@forEach
            val row = AnnotationEntity(
                bookIdentity = a.bookIdentity, kind = kind, locatorJson = a.locatorJson, text = a.text, note = a.note,
                color = a.color, chapter = a.chapter, progression = a.progression, createdAt = a.createdAt,
                updatedAt = a.updatedAt, uid = uid, deletedAt = a.deletedAt
            )
            val existing = annotations.byUid(uid)
            if (existing == null) annotations.insert(row) else annotations.update(row.copy(id = existing.id))
        }
        doc.books.forEach { (identity, b) ->
            if (b.updatedAt <= (local.books[identity]?.updatedAt ?: -1)) return@forEach
            val rows = db.bookDao().idsOf(identity).ifEmpty { return@forEach } // not on this device (yet)
            db.bookDao().setFinished(rows, b.finishedAt, now = b.updatedAt)
            val categories = db.categoryDao()
            categories.unlinkAll(rows)
            b.categories.forEach { name ->
                val id = categories.insert(CategoryEntity(name = name)).takeIf { it != -1L } ?: categories.idOf(name) ?: return@forEach
                categories.link(rows.map { BookCategoryEntity(it, id) })
            }
        }
        doc.settings?.let { s ->
            if (s.updatedAt <= (local.settings?.updatedAt ?: -1)) return@let
            val remote = runCatching { json.decodeFromString<ReadingSettings>(s.json) }.getOrNull() ?: return@let
            val (mine, _) = prefs.current()
            prefs.replaceFromSync(remote.copy(keepScreenOn = mine.keepScreenOn, volumeKeys = mine.volumeKeys), s.updatedAt)
        }
    }

    /** One round: pull, merge, apply locally, push if the file changed. Returns the merged document. */
    suspend fun run(core: BerylliumCore): SyncDoc {
        val remote = read(core, FILE) ?: SyncDoc()
        val local = export()
        val merged = merge(remote, local)
        apply(merged, local)
        // shortcut: no conditional write; a concurrent device's write can be lost here, but it re-merges its own data next run.
        if (merged != remote) core.write(FILE, merged.encode().toByteArray())
        return merged
    }

    /** The document at [path], or null if there is none. */
    suspend fun read(core: BerylliumCore, path: String): SyncDoc? = try {
        SyncDoc.decode(core.getBook(path).decodeToString())
    } catch (_: CoreError.NotFound) {
        null
    }

    private fun stripDeviceOnly(settings: ReadingSettings): String =
        JsonObject(json.encodeToJsonElement(ReadingSettings.serializer(), settings).jsonObject - DEVICE_ONLY).toString()

    companion object {
        const val FILE = ".beryllium/sync.json"
        const val BACKUPS = ".beryllium/backups/"
        private val DEVICE_ONLY = setOf("keepScreenOn", "volumeKeys")
        private val json = Json { ignoreUnknownKeys = true }

        fun of(context: Context) = ReadingSync(AppDatabase.getInstance(context), ReaderPreferencesStore(context))
    }
}

/** Syncs reading data with the chosen storage profile; does nothing without one. */
class ReadingSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val store = SyncStore(applicationContext)
        val target = store.target() ?: return Result.success()
        val restore = inputData.getString(KEY_RESTORE)
        return try {
            (applicationContext as Application).profileRepository().withCore(target) { core ->
                val sync = ReadingSync.of(applicationContext)
                if (restore != null) {
                    // The snapshot's items are stamped now, so they beat newer changes; later additions stay.
                    val snapshot = sync.read(core, restore) ?: error("Backup $restore is gone")
                    sync.apply(snapshot.bumped(System.currentTimeMillis()), sync.export())
                }
                val merged = sync.run(core)
                if (inputData.getBoolean(KEY_BACKUP, false)) {
                    val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
                    core.write("${ReadingSync.BACKUPS}backup-$stamp.json", merged.encode().toByteArray())
                }
            }
            store.succeeded(System.currentTimeMillis())
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("ReadingSync", "Sync to profile $target failed", e)
            store.failed(e.message ?: e.toString())
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val KEY_BACKUP = "backup"
        const val KEY_RESTORE = "restore"
    }
}

object ReadingSyncScheduler {
    private const val NOW = "reading-sync"
    private const val PERIODIC = "reading-sync-periodic"
    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /**
     * Runs a sync soon; queued after one that's already running, so its changes aren't missed.
     * [backup] also saves a snapshot; [restore] (a backup path) merges that snapshot back in first.
     */
    fun syncNow(context: Context, backup: Boolean = false, restore: String? = null) {
        val request = OneTimeWorkRequestBuilder<ReadingSyncWorker>()
            .setInputData(workDataOf(ReadingSyncWorker.KEY_BACKUP to backup, ReadingSyncWorker.KEY_RESTORE to restore))
            .setConstraints(online).build()
        WorkManager.getInstance(context).enqueueUniqueWork(NOW, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    fun schedulePeriodic(context: Context) {
        val request = PeriodicWorkRequestBuilder<ReadingSyncWorker>(6, TimeUnit.HOURS).setConstraints(online).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(PERIODIC)
        WorkManager.getInstance(context).cancelUniqueWork(NOW)
    }

    fun running(context: Context) = WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(NOW)
}
