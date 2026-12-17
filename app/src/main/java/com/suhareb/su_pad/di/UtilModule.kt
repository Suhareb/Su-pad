package com.suhareb.su_pad.di

import org.koin.android.ext.koin.androidContext
import org.koin.androidx.workmanager.dsl.workerOf
import org.koin.core.module.dsl.singleOf
import com.suhareb.su_pad.components.export.KeepImporter
import com.suhareb.su_pad.components.export.NotesBulkExport
import org.koin.dsl.module
import com.suhareb.su_pad.App
import com.suhareb.su_pad.BuildConfig
import com.suhareb.su_pad.components.MediaStorageManager
import com.suhareb.su_pad.components.backup.AutoBackupManager
import com.suhareb.su_pad.components.backup.BackupManager
import com.suhareb.su_pad.components.update.UpdateManager
import com.suhareb.su_pad.components.workers.AutoBackupWorker
import com.suhareb.su_pad.components.workers.UpdateCheckWorker
import com.suhareb.su_pad.components.workers.BinCleaningWorker
import com.suhareb.su_pad.components.workers.SyncWorker
import com.suhareb.su_pad.ui.reminders.ReminderManager
import com.suhareb.su_pad.ui.utils.ConnectionManager
import com.suhareb.su_pad.ui.utils.Toaster

object UtilModule {

    val utilModule = module {
        includes(RepositoryModule.repoModule, SyncModule.syncModule)

        workerOf(::BinCleaningWorker)
        workerOf(::SyncWorker)
        workerOf(::AutoBackupWorker)
        workerOf(::UpdateCheckWorker)

        single {
            MediaStorageManager(
                context = androidContext(),
                noteRepository = get(),
                mediaFolder = App.MEDIA_FOLDER
            )
        }

        single {
            BackupManager(
                BuildConfig.VERSION_CODE,
                noteRepository = get(),
                notebookRepository = get(),
                tagRepository = get(),
                reminderRepository = get(),
                idMappingRepository = get(),
                reminderManager = get(),
                context = androidContext(),
            )
        }
        singleOf(::AutoBackupManager)
        singleOf(::KeepImporter)
        singleOf(::NotesBulkExport)
        singleOf(::UpdateManager)
        singleOf(::ReminderManager)
        singleOf(::ConnectionManager)
        singleOf(::Toaster)
    }
}
