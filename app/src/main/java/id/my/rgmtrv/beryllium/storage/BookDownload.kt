package id.my.rgmtrv.beryllium.storage

import android.app.ActivityManager
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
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
import androidx.work.await
import androidx.work.workDataOf
import id.my.rgmtrv.beryllium.MainActivity
import id.my.rgmtrv.beryllium.data.AppDatabase
import id.my.rgmtrv.beryllium.data.BookEntity
import id.my.rgmtrv.beryllium.data.BookSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Null fraction: running, size not known yet. */
data class DownloadProgress(val fraction: Float?)

/**
 * Downloads a remote book in a foreground worker, so it carries on when the user leaves
 * the app; when done, a notification opens the book.
 */
object BookDownload {
    private const val TAG = "book-download"
    private const val BOOK_TAG = "book:"
    const val EXTRA_OPEN_BOOK = "id.my.rgmtrv.beryllium.OPEN_BOOK"

    private fun name(bookId: String) = "download-$bookId"

    /** Downloads [book] unless already running; returns whether it finished (an error is thrown). */
    suspend fun await(context: Context, book: BookEntity): Boolean {
        val request = OneTimeWorkRequestBuilder<BookDownloadWorker>()
            .setInputData(workDataOf(BookDownloadWorker.KEY_BOOK to book.id))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .addTag(TAG)
            .addTag(BOOK_TAG + book.id)
            .build()
        val work = WorkManager.getInstance(context)
        // KEEP: tapping a book that's already downloading waits for that download.
        work.enqueueUniqueWork(name(book.id), ExistingWorkPolicy.KEEP, request).await()
        val info = work.getWorkInfosForUniqueWorkFlow(name(book.id))
            .map { it.firstOrNull() }
            .first { it == null || it.state.isFinished } ?: return false
        return when (info.state) {
            WorkInfo.State.SUCCEEDED -> true
            WorkInfo.State.FAILED -> error(info.outputData.getString(BookDownloadWorker.KEY_ERROR) ?: "Download failed")
            else -> false
        }
    }

    /** Running and waiting downloads by book id. */
    fun progress(context: Context): Flow<Map<String, DownloadProgress>> =
        WorkManager.getInstance(context).getWorkInfosByTagFlow(TAG).map { infos ->
            infos.filter { !it.state.isFinished }.mapNotNull { info ->
                val id = info.tags.find { it.startsWith(BOOK_TAG) }?.removePrefix(BOOK_TAG) ?: return@mapNotNull null
                val done = info.progress.getLong(BookDownloadWorker.KEY_DONE, 0)
                val total = info.progress.getLong(BookDownloadWorker.KEY_TOTAL, -1)
                id to DownloadProgress(if (total > 0) done.toFloat() / total else null)
            }.toMap()
        }

    /** The downloaded file of [bookId], for the "ready" notification's tap; null if it's gone. */
    suspend fun openDownloaded(context: Context, bookId: String): Uri? {
        dismissReady(context, bookId)
        val dao = AppDatabase.getInstance(context).bookDao()
        val book = dao.getBook(bookId) ?: return null
        val file = RemoteBookCache.file(context, book).takeIf { it.length() > 0 } ?: return null
        dao.markOpened(bookId, System.currentTimeMillis())
        return Uri.fromFile(file)
    }

    fun dismissReady(context: Context, bookId: String) {
        context.getSystemService(NotificationManager::class.java).cancel(readyId(bookId))
    }

    internal fun readyId(bookId: String) = "ready:$bookId".hashCode()
}

class BookDownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val bookId = inputData.getString(KEY_BOOK) ?: return Result.failure()
        val book = AppDatabase.getInstance(applicationContext).bookDao().getBook(bookId) ?: return Result.failure()
        val source = book.source as? BookSource.Remote ?: return Result.failure()

        setForeground(foregroundInfo(book.title, -1))
        return try {
            var shown = -2
            (applicationContext as Application).profileRepository().withCore(source.profileId) { core ->
                RemoteBookCache.download(applicationContext, core, source.path, RemoteBookCache.cacheKey(book)) { done, total ->
                    val percent = if (total > 0) (done * 100 / total).toInt() else -1
                    if (percent != shown) { // per-chunk updates would flood the notification
                        shown = percent
                        setProgress(workDataOf(KEY_DONE to done, KEY_TOTAL to total))
                        setForeground(foregroundInfo(book.title, percent))
                    }
                }
            }
            notifyReady(book)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("BookDownload", "Download of ${source.path} failed", e)
            Result.failure(workDataOf(KEY_ERROR to (e.message ?: e.javaClass.simpleName)))
        }
    }

    private fun channels(): NotificationManager {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL_PROGRESS, "Book downloads", NotificationManager.IMPORTANCE_LOW))
            manager.createNotificationChannel(NotificationChannel(CHANNEL_READY, "Downloaded books", NotificationManager.IMPORTANCE_DEFAULT))
        }
        return manager
    }

    /** [percent] -1 shows an indeterminate bar. */
    private fun foregroundInfo(title: String, percent: Int): ForegroundInfo {
        channels()
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_PROGRESS)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(if (percent < 0) "Downloading…" else "Downloading, $percent%")
            .setProgress(100, percent.coerceAtLeast(0), percent < 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, "Cancel", WorkManager.getInstance(applicationContext).createCancelPendingIntent(id))
            .build()
        // One notification per worker; a fixed id would make parallel downloads fight over it.
        val notificationId = id.hashCode()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notificationId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    private fun notifyReady(book: BookEntity) {
        // On screen, the library opens the book itself (or its cover is ready to tap). A notification
        // posted now and cancelled by the app can lose that race and linger, so only post when away.
        val me = ActivityManager.RunningAppProcessInfo().also(ActivityManager::getMyMemoryState)
        if (me.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND) return
        val manager = channels()
        val intent = Intent(applicationContext, MainActivity::class.java)
            .putExtra(BookDownload.EXTRA_OPEN_BOOK, book.id)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val tap = PendingIntent.getActivity(
            applicationContext, BookDownload.readyId(book.id), intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_READY)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(book.title)
            .setContentText("Downloaded. Tap to read.")
            .setContentIntent(tap)
            .setAutoCancel(true)
            .build()
        // Without the notification permission this is dropped; the cover still opens the book.
        if (manager.areNotificationsEnabled()) manager.notify(BookDownload.readyId(book.id), notification)
    }

    companion object {
        const val KEY_BOOK = "bookId"
        const val KEY_DONE = "done"
        const val KEY_TOTAL = "total"
        const val KEY_ERROR = "error"
        private const val CHANNEL_PROGRESS = "book-download"
        private const val CHANNEL_READY = "book-ready"
    }
}
