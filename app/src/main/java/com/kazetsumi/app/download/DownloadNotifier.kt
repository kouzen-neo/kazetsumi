package com.kazetsumi.app.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import com.kazetsumi.app.R
import com.kazetsumi.app.engine.EngineFailure
import java.util.UUID

/** Progress and result notifications for downloads. */
class DownloadNotifier(
    private val context: Context,
) {
    fun createChannels() {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_PROGRESS,
                context.getString(R.string.channel_downloads),
                NotificationManager.IMPORTANCE_LOW,
            ).apply { description = context.getString(R.string.channel_downloads_description) },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_RESULTS,
                context.getString(R.string.channel_results),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = context.getString(R.string.channel_results_description) },
        )
    }

    fun progress(
        workId: UUID,
        title: String,
        page: Int,
        count: Int,
    ): ForegroundInfo {
        val cancel = WorkManager.getInstance(context).createCancelPendingIntent(workId)
        val notification =
            NotificationCompat
                .Builder(context, CHANNEL_PROGRESS)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(title)
                .setContentText(
                    if (count > 0) context.resources.getQuantityString(R.plurals.notification_progress, count, page, count) else null,
                ).setProgress(count, page, count == 0)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setGroup(GROUP)
                .addAction(0, context.getString(R.string.cancel), cancel)
                .build()
        val id = progressId(workId)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(id, notification)
        }
    }

    /** Shown when a chapter finishes or fails; silently skipped without the permission. */
    fun result(
        workId: UUID,
        title: String,
        pages: Int,
        failure: EngineFailure?,
    ) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        val builder =
            NotificationCompat
                .Builder(context, CHANNEL_RESULTS)
                .setContentTitle(title)
                .setAutoCancel(true)
                .setGroup(GROUP)
        if (failure == null) {
            builder
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentText(context.resources.getQuantityString(R.plurals.state_done, pages, pages))
                .setSubText(context.getString(R.string.notification_done))
        } else {
            builder
                .setSmallIcon(android.R.drawable.stat_notify_error)
                .setContentText(failure.message)
                .setSubText(context.getString(R.string.notification_failed))
        }
        try {
            manager.notify(resultId(workId), builder.build())
        } catch (e: SecurityException) {
            Log.w(TAG, "Notification permission revoked before posting the result", e)
        }
    }

    private fun progressId(workId: UUID) = workId.hashCode()

    private fun resultId(workId: UUID) = workId.hashCode() + RESULT_ID_OFFSET

    private companion object {
        const val TAG = "DownloadNotifier"
        const val CHANNEL_PROGRESS = "downloads"
        const val CHANNEL_RESULTS = "download_results"
        const val GROUP = "com.kazetsumi.app.DOWNLOADS"
        const val RESULT_ID_OFFSET = 1
    }
}
