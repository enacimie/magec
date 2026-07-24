package com.simploid.runtime.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

abstract class SyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    companion object {
        const val WORK_NAME = "simploid_sync"
        var syncEngine: SyncEngine? = null

        fun schedule(context: Context, intervalMinutes: Long = 15) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<SyncWorkerImpl>(
                intervalMinutes, TimeUnit.MINUTES,
            )
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(
                    WORK_NAME,
                    androidx.work.ExistingPeriodicWorkPolicy.KEEP,
                    request,
                )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}

class SyncWorkerImpl(
    context: Context,
    params: WorkerParameters,
) : SyncWorker(context, params) {

    override suspend fun doWork(): Result {
        val engine = syncEngine ?: return Result.success()
        return try {
            val pushed = engine.pushPending()
            val pulled = engine.pullRemote()
            val deleted = engine.pushDeletes()
            Result.success(
                androidx.work.workDataOf(
                    "pushed" to pushed,
                    "pulled" to pulled,
                    "deleted" to deleted,
                )
            )
        } catch (e: Exception) {
            if (runAttemptCount < 3) Result.retry()
            else Result.failure()
        }
    }
}