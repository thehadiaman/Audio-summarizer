package com.hadiaman.callsum.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.hadiaman.callsum.data.remote.GeminiException
import com.hadiaman.callsum.data.repository.CallRepository
import com.hadiaman.callsum.domain.model.CallStatus
import com.hadiaman.callsum.notifications.Notifier
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

@HiltWorker
class SummarizeCallWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val summarizer: CallSummarizer,
    private val calls: CallRepository,
    private val notifier: Notifier,
) : CoroutineWorker(context, params) {

    private val callId: Long get() = inputData.getLong(KEY_CALL_ID, -1)

    override suspend fun doWork(): Result {
        if (callId < 0) return Result.failure()
        return try {
            val (_, summary) = summarizer.summarize(callId, inputData.getString(KEY_LANGUAGE))
            notifier.summaryReady(callId, summary)
            Result.success()
        } catch (e: CancellationException) {
            // Stopped by the system (e.g. network lost). WorkManager reschedules us; reflect that in the UI.
            withContext(NonCancellable) { calls.setStatus(callId, CallStatus.QUEUED) }
            throw e
        } catch (e: GeminiException) {
            if (e.retryable && runAttemptCount + 1 < MAX_ATTEMPTS) {
                calls.setStatus(callId, CallStatus.QUEUED, e.message)
                Result.retry()
            } else {
                fail(e.message)
            }
        } catch (e: RecordingException) {
            fail(e.message)
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val name = calls.getCall(callId)?.displayName ?: "call"
        return ForegroundInfo(Notifier.PROGRESS_NOTIFICATION_ID, notifier.progress(name))
    }

    private suspend fun fail(message: String?): Result {
        val reason = message ?: "Unknown error"
        calls.setStatus(callId, CallStatus.FAILED, reason)
        notifier.summaryFailed(callId, calls.getCall(callId)?.displayName ?: "call", reason)
        return Result.failure()
    }

    companion object {
        const val KEY_CALL_ID = "call_id"
        const val KEY_LANGUAGE = "summary_language"
        const val MAX_ATTEMPTS = 5
    }
}
