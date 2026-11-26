package com.hadiaman.callsum.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.hadiaman.callsum.MainActivity
import com.hadiaman.callsum.R
import com.hadiaman.callsum.domain.model.CallSummary
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class Notifier @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val manager = NotificationManagerCompat.from(context)

    fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val summaries = NotificationChannel(
            CHANNEL_SUMMARIES,
            context.getString(R.string.channel_summaries),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = context.getString(R.string.channel_summaries_description) }
        val progress = NotificationChannel(
            CHANNEL_PROGRESS,
            context.getString(R.string.channel_progress),
            NotificationManager.IMPORTANCE_LOW,
        ).apply { description = context.getString(R.string.channel_progress_description) }
        manager.createNotificationChannels(listOf(summaries, progress))
    }

    fun summaryReady(callId: Long, summary: CallSummary) {
        val notification = NotificationCompat.Builder(context, CHANNEL_SUMMARIES)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(summary.title)
            .setContentText(summary.overview)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summary.overview))
            .setContentIntent(openCall(callId))
            .setAutoCancel(true)
            .build()
        notify(notificationId(callId), notification)
    }

    fun summaryFailed(callId: Long, callName: String, reason: String) {
        val notification = NotificationCompat.Builder(context, CHANNEL_SUMMARIES)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notification_failed, callName))
            .setContentText(reason)
            .setStyle(NotificationCompat.BigTextStyle().bigText(reason))
            .setContentIntent(openCall(callId))
            .setAutoCancel(true)
            .build()
        notify(notificationId(callId), notification)
    }

    /** Ongoing notification used when WorkManager runs the job as a foreground service (Android 11 and lower). */
    fun progress(callName: String): Notification =
        NotificationCompat.Builder(context, CHANNEL_PROGRESS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notification_processing, callName))
            .setProgress(0, 0, true)
            .setOngoing(true)
            .setSilent(true)
            .build()

    private fun notify(id: Int, notification: Notification) {
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) manager.notify(id, notification)
    }

    private fun openCall(callId: Long): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_CALL_ID, callId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context,
            notificationId(callId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val EXTRA_CALL_ID = "com.hadiaman.callsum.CALL_ID"
        const val PROGRESS_NOTIFICATION_ID = 1
        private const val CHANNEL_SUMMARIES = "summaries"
        private const val CHANNEL_PROGRESS = "progress"

        private fun notificationId(callId: Long) = 1000 + (callId % 100_000).toInt()
    }
}
