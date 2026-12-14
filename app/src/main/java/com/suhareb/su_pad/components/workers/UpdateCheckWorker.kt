package com.suhareb.su_pad.components.workers

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.content.getSystemService
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.suhareb.su_pad.App
import com.suhareb.su_pad.R
import com.suhareb.su_pad.components.update.UpdateManager
import com.suhareb.su_pad.preferences.AutoUpdateCheck
import com.suhareb.su_pad.preferences.PreferenceRepository
import com.suhareb.su_pad.ui.MainActivity
import kotlinx.coroutines.flow.first

/** Periodically asks GitHub for a newer release and posts a notification once per new version. */
class UpdateCheckWorker(
    private val preferenceRepository: PreferenceRepository,
    private val updateManager: UpdateManager,
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (preferenceRepository.get<AutoUpdateCheck>().first() == AutoUpdateCheck.DISABLED) return Result.success()

        updateManager.lastCheckTime = System.currentTimeMillis()
        when (val result = updateManager.checkForUpdate()) {
            is UpdateManager.CheckResult.Available -> notifyUpdate(result.info)
            is UpdateManager.CheckResult.UpToDate -> Unit
            is UpdateManager.CheckResult.Failed -> return Result.retry()
        }
        return Result.success()
    }

    private fun notifyUpdate(info: UpdateManager.UpdateInfo) {
        if (updateManager.skippedVersion == info.tag) return
        if (updateManager.lastNotifiedVersion == info.tag) return

        val notificationManager = applicationContext.getSystemService<NotificationManager>() ?: return

        val intent = Intent(applicationContext, MainActivity::class.java)
            .setAction(ACTION_SHOW_UPDATE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pendingIntent = PendingIntent.getActivity(
            applicationContext, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, App.UPDATES_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_icon)
            .setContentTitle(applicationContext.getString(R.string.update_available_title, info.versionName))
            .setContentText(applicationContext.getString(R.string.update_notification_text))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(NOTIFICATION_ID, notification)
        updateManager.lastNotifiedVersion = info.tag
    }

    companion object {
        const val ACTION_SHOW_UPDATE = "com.suhareb.su_pad.SHOW_UPDATE"
        private const val NOTIFICATION_ID = 0x5D0A7E
    }
}
