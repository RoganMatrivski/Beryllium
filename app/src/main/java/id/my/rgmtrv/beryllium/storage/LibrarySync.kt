package id.my.rgmtrv.beryllium.storage

import id.my.rgmtrv.beryllium.sync.ReadingSyncScheduler
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.provider.DocumentsContract
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import id.my.rgmtrv.beryllium.core.BerylliumCore
import id.my.rgmtrv.beryllium.core.ObjectMeta
import id.my.rgmtrv.beryllium.core.fingerprint
import id.my.rgmtrv.beryllium.data.AppDatabase
import id.my.rgmtrv.beryllium.data.BookEntity
import id.my.rgmtrv.beryllium.data.BookSource
import id.my.rgmtrv.beryllium.epub.PublicationRepository
import id.my.rgmtrv.beryllium.library.BookImporter
import id.my.rgmtrv.beryllium.library.CoverStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.atomic.AtomicInteger

/** Library id of a remote file: one row per file, see BookEntity. */
fun remoteBookId(profileId: Long, path: String) = "remote:$profileId:$path"

data class SyncPlan(val toFetch: List<String>, val toDelete: List<String>)

/**
 * [listing] and [existing] map book id to fingerprint. Fetch what's new or
 * changed; delete what's gone from the bucket.
 */
fun planSync(listing: Map<String, String>, existing: Map<String, String?>): SyncPlan = SyncPlan(
    toFetch = listing.filter { (id, fp) -> existing[id] != fp }.keys.toList(),
    toDelete = existing.keys.filter { it !in listing }
)

data class SyncProgress(val done: Int, val total: Int)

object LibrarySync {
    private const val TAG = "library-sync"

    /** Cloud profiles wait for a network; folders scan straight away. */
    suspend fun enqueue(context: Context, profileId: Long) {
        val scheme = AppDatabase.getInstance(context).storageProfileDao().get(profileId)?.scheme ?: return
        val request = OneTimeWorkRequestBuilder<LibrarySyncWorker>()
            .setInputData(workDataOf(LibrarySyncWorker.KEY_PROFILE to profileId))
            .setConstraints(
                if (scheme == StorageScheme.FOLDER.id) Constraints.NONE
                else Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            )
            .addTag(TAG)
            .build()
        // KEEP: a sync already running for this profile continues instead of restarting.
        WorkManager.getInstance(context).enqueueUniqueWork("sync-$profileId", ExistingWorkPolicy.KEEP, request)
    }

    fun cancel(context: Context, profileId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork("sync-$profileId")
    }

    /** Combined progress of all running syncs, or null when none is running. */
    fun progress(context: Context): Flow<SyncProgress?> =
        WorkManager.getInstance(context).getWorkInfosByTagFlow(TAG).map { infos ->
            val running = infos.filter { it.state == WorkInfo.State.RUNNING }
            if (running.isEmpty()) null
            else SyncProgress(
                running.sumOf { it.progress.getInt(LibrarySyncWorker.KEY_DONE, 0) },
                running.sumOf { it.progress.getInt(LibrarySyncWorker.KEY_TOTAL, 0) }
            )
        }
}

/**
 * Brings one storage profile's books into the library: lists the bucket or folder,
 * then reads metadata + cover only for new or changed files, saving each as it
 * arrives, so an interrupted sync resumes where it stopped.
 */
class LibrarySyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val profileId = inputData.getLong(KEY_PROFILE, -1)
        val repository = (applicationContext as Application).profileRepository()
        val scheme = repository.scheme(profileId) ?: return Result.failure()

        setForeground(foregroundInfo(0, 0))
        return try {
            val failed = if (scheme == StorageScheme.FOLDER.id) syncFolder(repository, profileId) else repository.withCore(profileId) { core ->
                core.check()
                val listing = core.getBooks("", true).associateBy { remoteBookId(profileId, it.path) }
                val plan = applyPlan(profileId, listing.mapValues { fingerprint(it.value).toString() })
                fetchAll(core, profileId, plan.toFetch.map { listing.getValue(it) })
            }
            // New books can take the finished marks and categories sync is holding for them.
            ReadingSyncScheduler.syncNow(applicationContext)
            Result.success(workDataOf(KEY_FAILED to failed))
        } catch (e: CancellationException) {
            throw e
        } catch (e: SecurityException) {
            // The folder's access grant is gone (folder deleted or access revoked); retrying won't help.
            Log.w("LibrarySync", "Lost access to folder of profile $profileId", e)
            Result.failure()
        } catch (e: Exception) {
            Log.w("LibrarySync", "Sync of profile $profileId failed", e)
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    /** Diffs [listing] (id to fingerprint) against the library and deletes what's gone. */
    private suspend fun applyPlan(profileId: Long, listing: Map<String, String>): SyncPlan {
        val bookDao = AppDatabase.getInstance(applicationContext).bookDao()
        val plan = planSync(listing, bookDao.profileIndex(profileId).associate { it.id to it.fingerprint })
        plan.toDelete.chunked(500).forEach { bookDao.deleteBooks(it) } // SQLite caps bound params
        return plan
    }

    private suspend fun fetchAll(core: BerylliumCore, profileId: Long, metas: List<ObjectMeta>): Int {
        val bookDao = AppDatabase.getInstance(applicationContext).bookDao()
        return forEachParallel(metas, 8, { it.path }) { meta ->
            val id = remoteBookId(profileId, meta.path)
            val epub = core.getBookMetadata(meta.path, true, false, meta.size) // listing's size skips a stat per book
            bookDao.upsertMetadata(
                BookEntity(
                    id = id,
                    source = BookSource.Remote(profileId, meta.path),
                    title = epub.title?.takeIf { it.isNotBlank() }
                        ?: meta.path.substringAfterLast('/').removeSuffix(".epub"),
                    author = epub.author,
                    coverImagePath = epub.coverImage?.let { CoverStore.save(applicationContext, id, it) },
                    dateAdded = meta.lastModified.toLong().takeIf { it > 0 } ?: System.currentTimeMillis(),
                    lastOpened = null,
                    profileId = profileId,
                    fingerprint = fingerprint(meta).toString(),
                    // A guess (core reads the first dc:identifier); opening the book corrects it.
                    identity = epub.identifier?.takeIf { it.isNotBlank() }
                )
            )
        }
    }

    /** A folder profile: walk the picked tree and read new or changed EPUBs with Readium. */
    private suspend fun syncFolder(repository: StorageProfileRepository, profileId: Long): Int {
        val tree = repository.folderTree(profileId) ?: error("Folder profile $profileId has no folder")
        val files = FolderScanner.list(applicationContext.contentResolver, tree)
            .associateBy { folderBookId(profileId, it.documentId) }
        val plan = applyPlan(profileId, files.mapValues { folderFingerprint(it.value.size, it.value.lastModified) })

        val bookDao = AppDatabase.getInstance(applicationContext).bookDao()
        val importer = BookImporter(applicationContext, PublicationRepository(applicationContext), bookDao)
        return forEachParallel(plan.toFetch.map { files.getValue(it) }, 4, { it.name }) { file ->
            val id = folderBookId(profileId, file.documentId)
            val uri = DocumentsContract.buildDocumentUriUsingTree(tree, file.documentId)
            val meta = importer.readMetadata(uri) { id }.getOrThrow()
            bookDao.upsertMetadata(
                BookEntity(
                    id = id,
                    source = BookSource.Local(uri.toString()),
                    title = meta.title ?: file.name.removeSuffix(".epub"),
                    author = meta.author,
                    coverImagePath = meta.coverPath,
                    dateAdded = file.lastModified.takeIf { it > 0 } ?: System.currentTimeMillis(),
                    lastOpened = null,
                    profileId = profileId,
                    fingerprint = folderFingerprint(file.size, file.lastModified),
                    identity = meta.identity
                )
            )
        }
    }

    /**
     * Runs [read] on every item, [parallel] at a time, reporting progress. A failing item is
     * logged and skipped; returns how many failed (they're retried next sync).
     */
    private suspend fun <T> forEachParallel(items: List<T>, parallel: Int, label: (T) -> String, read: suspend (T) -> Unit): Int {
        val done = AtomicInteger()
        val failed = AtomicInteger()
        val permits = Semaphore(parallel)
        setProgress(workDataOf(KEY_DONE to 0, KEY_TOTAL to items.size))

        coroutineScope {
            items.forEach { item ->
                launch {
                    permits.withPermit {
                        try {
                            read(item)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            failed.incrementAndGet()
                            Log.w("LibrarySync", "Skipping ${label(item)}", e)
                        }
                        val n = done.incrementAndGet()
                        if (n % 10 == 0 || n == items.size) {
                            setProgress(workDataOf(KEY_DONE to n, KEY_TOTAL to items.size))
                            setForeground(foregroundInfo(n, items.size))
                        }
                    }
                }
            }
        }
        return failed.get()
    }

    private fun foregroundInfo(done: Int, total: Int): ForegroundInfo {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "Library sync", NotificationManager.IMPORTANCE_LOW))
        }
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("Syncing library")
            .setContentText(if (total == 0) "Listing books…" else "$done of $total books")
            .setProgress(total, done, total == 0)
            .setOngoing(true)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val KEY_PROFILE = "profileId"
        const val KEY_DONE = "done"
        const val KEY_TOTAL = "total"
        const val KEY_FAILED = "failed"
        private const val CHANNEL = "library-sync"
        private const val NOTIFICATION_ID = 1001
    }
}
