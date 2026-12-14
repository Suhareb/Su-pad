package com.suhareb.su_pad.components.backup

import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.suhareb.su_pad.App
import com.suhareb.su_pad.R
import com.suhareb.su_pad.components.workers.AutoBackupWorker
import com.suhareb.su_pad.preferences.AutoBackupFrequency
import com.suhareb.su_pad.preferences.BackupStrategy
import com.suhareb.su_pad.preferences.PreferenceRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

/**
 * Writes a zip backup into the folder the user picked, as often as the chosen [AutoBackupFrequency].
 *
 * [AutoBackupWorker] wakes up every few hours and calls [runIfDue]; nothing needs rescheduling when the
 * frequency changes, the next wake-up simply sees the new value.
 */
class AutoBackupManager(
    private val context: Context,
    private val backupManager: BackupManager,
    private val preferenceRepository: PreferenceRepository,
) {

    sealed interface Outcome {
        data object NotDue : Outcome
        data object NotConfigured : Outcome
        data class Done(val file: Uri) : Outcome
        data class Failed(val reason: String) : Outcome
    }

    suspend fun runIfDue(force: Boolean = false): Outcome {
        val frequency = preferenceRepository.get<AutoBackupFrequency>().first()
        if (frequency == AutoBackupFrequency.DISABLED && !force) return Outcome.NotConfigured

        val folder = preferenceRepository.getEncryptedString(PreferenceRepository.AUTO_BACKUP_LOCATION).first()
        if (folder.isBlank()) return Outcome.NotConfigured

        val lastRun = preferenceRepository.getEncryptedString(PreferenceRepository.AUTO_BACKUP_LAST_RUN)
            .first().toLongOrNull() ?: 0L
        val now = System.currentTimeMillis()
        val interval = TimeUnit.DAYS.toMillis(frequency.intervalDays)
        // A small tolerance so a "daily" backup is not skipped because the last one ran a few minutes later in the day.
        if (!force && now - lastRun < interval - TOLERANCE_MS) return Outcome.NotDue

        val outcome = createBackup(folder.toUri())
        if (outcome is Outcome.Done) {
            preferenceRepository.putEncryptedStrings(PreferenceRepository.AUTO_BACKUP_LAST_RUN to now.toString())
        } else if (outcome is Outcome.Failed) {
            notifyFailure(outcome.reason)
        }
        return outcome
    }

    private suspend fun createBackup(treeUri: Uri): Outcome {
        val tree = DocumentFile.fromTreeUri(context, treeUri)
        if (tree == null || !tree.exists() || !tree.canWrite()) {
            return Outcome.Failed(context.getString(R.string.auto_backup_folder_unavailable))
        }

        val handler = when (preferenceRepository.get<BackupStrategy>().first()) {
            BackupStrategy.INCLUDE_FILES -> AttachmentHandler.IncludeFiles(context)
            BackupStrategy.KEEP_INFO -> AttachmentHandler.KeepInfoOnly
            BackupStrategy.KEEP_NOTHING -> AttachmentHandler.KeepNothing
        }

        return try {
            val backup = backupManager.createBackup(notes = null, attachmentHandler = handler)

            val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm"))
            val file = tree.createFile("application/zip", "su-pad_auto_backup_$stamp")
                ?: return Outcome.Failed(context.getString(R.string.auto_backup_folder_unavailable))

            var error: Throwable? = null
            backupManager.createBackupZipFile(
                backup.serialize(),
                handler,
                file.uri,
                object : ProgressHandler {
                    override fun onProgressChanged(current: Int, max: Int) {}
                    override fun onCompletion() {}
                    override fun onFailure(e: Throwable) {
                        error = e
                    }
                }
            )

            val failure = error
            if (failure != null) {
                file.delete() // do not leave a broken zip behind
                Outcome.Failed(failure.message ?: failure.javaClass.simpleName)
            } else {
                Outcome.Done(file.uri)
            }
        } catch (t: Throwable) {
            Outcome.Failed(t.message ?: t.javaClass.simpleName)
        }
    }

    private fun notifyFailure(reason: String) {
        val manager = context.getSystemService<NotificationManager>() ?: return
        val notification = NotificationCompat.Builder(context, App.BACKUPS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_icon)
            .setContentTitle(context.getString(R.string.auto_backup_failed))
            .setContentText(reason)
            .setStyle(NotificationCompat.BigTextStyle().bigText(reason))
            .setAutoCancel(true)
            .build()
        manager.notify(FAILURE_NOTIFICATION_ID, notification)
    }

    /** Runs a backup right away (used after the user turns the feature on, and by "Back up now"). */
    fun runNow(force: Boolean) {
        val request = OneTimeWorkRequestBuilder<AutoBackupWorker>()
            .setInputData(workDataOf(AutoBackupWorker.KEY_FORCE to force))
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(AutoBackupWorker.NOW_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    companion object {
        private const val TOLERANCE_MS = 60 * 60 * 1000L
        private const val FAILURE_NOTIFICATION_ID = 0x5D0B4C
    }
}
