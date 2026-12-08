package id.my.rgmtrv.beryllium.storage

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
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

    fun enqueue(context: Context, profileId: Long) {
        val request = OneTimeWorkRequestBuilder<LibrarySyncWorker>()
            .setInputData(workDataOf(LibrarySyncWorker.KEY_PROFILE to profileId))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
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
 * Brings one storage profile's books into the library: lists the bucket, then
 * reads metadata + cover only for new or changed files, saving each as it
 * arrives, so an interrupted sync resumes where it stopped.
 */
class LibrarySyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val profileId = inputData.getLong(KEY_PROFILE, -1)
        val repository = (applicationContext as Application).profileRepository()
        if (profileId !in repository.ids()) return Result.failure()
        val bookDao = AppDatabase.getInstance(applicationContext).bookDao()

        setForeground(foregroundInfo(0, 0))
        return try {
            val failed = repository.withCore(profileId) { core ->
                core.check()
                val listing = core.getBooks("", true).associateBy { remoteBookId(profileId, it.path) }
                val existing = bookDao.remoteIndex(profileId).associate { it.id to it.fingerprint }
                val plan = planSync(listing.mapValues { fingerprint(it.value).toString() }, existing)

                plan.toDelete.chunked(500).forEach { bookDao.deleteBooks(it) } // SQLite caps bound params
                fetchAll(core, profileId, plan.toFetch.map { listing.getValue(it) })
            }
            Result.success(workDataOf(KEY_FAILED to failed))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("LibrarySync", "Sync of profile $profileId failed", e)
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    /** Returns how many books couldn't be read; those are retried next sync. */
    private suspend fun fetchAll(core: BerylliumCore, profileId: Long, metas: List<ObjectMeta>): Int {
        val bookDao = AppDatabase.getInstance(applicationContext).bookDao()
        val done = AtomicInteger()
        val failed = AtomicInteger()
        val parallel = Semaphore(8)
        setProgress(workDataOf(KEY_DONE to 0, KEY_TOTAL to metas.size))

        coroutineScope {
            metas.forEach { meta ->
                launch {
                    parallel.withPermit {
                        try {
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
                                    fingerprint = fingerprint(meta).toString()
                                )
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            failed.incrementAndGet()
                            Log.w("LibrarySync", "Skipping ${meta.path}", e)
                        }
                        val n = done.incrementAndGet()
                        if (n % 10 == 0 || n == metas.size) {
                            setProgress(workDataOf(KEY_DONE to n, KEY_TOTAL to metas.size))
                            setForeground(foregroundInfo(n, metas.size))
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
