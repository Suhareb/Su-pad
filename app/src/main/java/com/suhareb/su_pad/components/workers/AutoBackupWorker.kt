package com.suhareb.su_pad.components.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.suhareb.su_pad.components.backup.AutoBackupManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AutoBackupWorker(
    private val autoBackupManager: AutoBackupManager,
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val force = inputData.getBoolean(KEY_FORCE, false)
        when (autoBackupManager.runIfDue(force)) {
            is AutoBackupManager.Outcome.Failed -> Result.failure()
            else -> Result.success()
        }
    }

    companion object {
        const val KEY_FORCE = "force"
        const val PERIODIC_WORK_NAME = "AUTO_BACKUP"
        const val NOW_WORK_NAME = "AUTO_BACKUP_NOW"
    }
}
