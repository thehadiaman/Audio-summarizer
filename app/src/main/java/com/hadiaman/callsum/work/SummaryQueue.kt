package com.hadiaman.callsum.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.hadiaman.callsum.data.repository.CallRepository
import com.hadiaman.callsum.domain.model.CallStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Schedules calls for summarisation. Work survives app restarts and waits for a network connection. */
interface SummaryQueue {
    /**
     * Queues [callId]; with [replace], restarts it even if it's already queued (used for "re-summarise").
     * [summaryLanguage] overrides the language from Settings for this one run.
     */
    suspend fun enqueue(callId: Long, replace: Boolean = false, summaryLanguage: String? = null)

    fun cancel(callId: Long)
}

@Singleton
class WorkManagerSummaryQueue @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val calls: CallRepository,
) : SummaryQueue {

    private val workManager get() = WorkManager.getInstance(context)

    override suspend fun enqueue(callId: Long, replace: Boolean, summaryLanguage: String?) {
        calls.setStatus(callId, CallStatus.QUEUED)
        val request = OneTimeWorkRequestBuilder<SummarizeCallWorker>()
            .setInputData(
                workDataOf(
                    SummarizeCallWorker.KEY_CALL_ID to callId,
                    SummarizeCallWorker.KEY_LANGUAGE to summaryLanguage,
                ),
            )
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(TAG)
            .build()
        workManager.enqueueUniqueWork(
            uniqueName(callId),
            if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            request,
        )
    }

    override fun cancel(callId: Long) {
        workManager.cancelUniqueWork(uniqueName(callId))
    }

    private companion object {
        const val TAG = "summarize"
        fun uniqueName(callId: Long) = "summarize-$callId"
    }
}
