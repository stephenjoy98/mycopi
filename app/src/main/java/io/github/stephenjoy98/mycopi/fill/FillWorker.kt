package io.github.stephenjoy98.mycopi.fill

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import io.github.stephenjoy98.mycopi.R
import io.github.stephenjoy98.mycopi.contacts.Assign
import io.github.stephenjoy98.mycopi.contacts.ContactsRepo
import io.github.stephenjoy98.mycopi.data.Prefs
import io.github.stephenjoy98.mycopi.ui.MainActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Progress of "Fill in pictures", for the screen (same process as the worker). */
data class FillProgress(
    val running: Boolean = false,
    val finished: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val failed: Int = 0,
    val stopped: Boolean = false,
    /** Small copies of the pictures made so far, newest last (at most [FillState.KEPT]). */
    val recent: List<Bitmap> = emptyList(),
)

object FillState {
    const val KEPT = 40
    private val _progress = MutableStateFlow(FillProgress())
    val progress: StateFlow<FillProgress> = _progress

    internal fun update(f: (FillProgress) -> FillProgress) { _progress.value = f(_progress.value) }

    /** Clears a finished run so the screen starts from the options again. */
    fun reset() { if (!_progress.value.running) _progress.value = FillProgress() }

    fun start(context: Context, everyone: Boolean) {
        _progress.value = FillProgress(running = true)
        val request = OneTimeWorkRequestBuilder<FillWorker>().setInputData(workDataOf(FillWorker.EVERYONE to everyone)).build()
        WorkManager.getInstance(context).enqueueUniqueWork(FillWorker.NAME, ExistingWorkPolicy.KEEP, request)
    }

    fun stop(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(FillWorker.NAME)
        update { it.copy(running = false, finished = true, stopped = true) }
    }
}

/** Makes and sets pictures for every contact without one (or every contact), in the background. */
class FillWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val everyone = inputData.getBoolean(EVERYONE, false)
        val context = applicationContext
        val made = Prefs.made.value
        val targets = ContactsRepo.all(context).filter { everyone || !it.hasPhoto }
        FillState.update { FillProgress(running = true, total = targets.size) }
        runCatching { setForeground(foregroundInfo(0, targets.size)) }
            .onFailure { Log.w(NAME, "couldn't run in the foreground", it) }
        val options = Prefs.pictureOptions()
        var done = 0
        var failed = 0
        try {
            for (contact in targets) {
                if (isStopped) break
                // Keep the version (and style) of pictures Mycopi already set, so filling again doesn't reshuffle them.
                val previous = made[contact.id]
                val opts = if (previous != null) options.copy(style = previous.style, showLetter = previous.showLetter) else options
                when (val r = Assign.set(context, contact, previous?.version ?: 0, opts)) {
                    is Assign.Result.Done -> {
                        done++
                        val small = Bitmap.createScaledBitmap(r.bitmap, 144, 144, true)
                        FillState.update { it.copy(done = done, recent = (it.recent + small).takeLast(FillState.KEPT)) }
                    }
                    else -> failed++
                }
                FillState.update { it.copy(failed = failed) }
                if ((done + failed) % 3 == 0) runCatching { setForeground(foregroundInfo(done + failed, targets.size)) }
            }
        } catch (e: CancellationException) {
            FillState.update { it.copy(running = false, finished = true, stopped = true) }
            throw e
        }
        FillState.update { it.copy(running = false, finished = true, stopped = isStopped) }
        notifyFinished(done)
        return Result.success()
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = foregroundInfo(0, 0)

    private fun foregroundInfo(progress: Int, total: Int): ForegroundInfo {
        ensureChannel(applicationContext)
        val n = NotificationCompat.Builder(applicationContext, CHANNEL)
            .setSmallIcon(R.drawable.ic_auto_awesome)
            .setContentTitle(applicationContext.getString(R.string.fill_notification_title))
            .setContentText(applicationContext.getString(R.string.fill_progress, progress, total))
            .setProgress(total, progress, total == 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(MainActivity.openIntent(applicationContext, MainActivity.OPEN_FILL))
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIFICATION_ID, n)
        }
    }

    private fun notifyFinished(done: Int) {
        val nm = applicationContext.getSystemService(NotificationManager::class.java)
        ensureChannel(applicationContext)
        val n = NotificationCompat.Builder(applicationContext, CHANNEL)
            .setSmallIcon(R.drawable.ic_auto_awesome)
            .setContentTitle(applicationContext.resources.getQuantityString(R.plurals.fill_done, done, done))
            .setAutoCancel(true)
            .setContentIntent(MainActivity.openIntent(applicationContext, MainActivity.OPEN_FILL))
            .build()
        runCatching { nm.notify(DONE_ID, n) }
    }

    companion object {
        const val NAME = "fill"
        const val EVERYONE = "everyone"
        private const val CHANNEL = "fill"
        private const val NOTIFICATION_ID = 1
        private const val DONE_ID = 2

        fun ensureChannel(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL, context.getString(R.string.fill_channel), NotificationManager.IMPORTANCE_LOW),
                )
            }
        }
    }
}
