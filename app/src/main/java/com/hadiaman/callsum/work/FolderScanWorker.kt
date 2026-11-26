package com.hadiaman.callsum.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.hadiaman.callsum.data.importer.FolderScanner
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@HiltWorker
class FolderScanWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val scanner: FolderScanner,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        scanner.scan()
        return Result.success()
    }
}

/** Keeps the linked recorder folder in sync: every 15 minutes (WorkManager's minimum) and on demand. */
@Singleton
class FolderWatch @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val workManager get() = WorkManager.getInstance(context)

    fun start() {
        workManager.enqueueUniquePeriodicWork(
            PERIODIC,
            ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<FolderScanWorker>(15, TimeUnit.MINUTES).build(),
        )
        scanNow()
    }

    fun stop() {
        workManager.cancelUniqueWork(PERIODIC)
        workManager.cancelUniqueWork(ONE_OFF)
    }

    fun scanNow() {
        workManager.enqueueUniqueWork(
            ONE_OFF,
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<FolderScanWorker>().build(),
        )
    }

    private companion object {
        const val PERIODIC = "folder-scan-periodic"
        const val ONE_OFF = "folder-scan-now"
    }
}
