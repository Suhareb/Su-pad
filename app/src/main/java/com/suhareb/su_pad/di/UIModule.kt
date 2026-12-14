package com.suhareb.su_pad.di

import org.koin.android.ext.koin.androidApplication
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import com.suhareb.su_pad.ui.ActivityViewModel
import com.suhareb.su_pad.ui.archive.ArchiveViewModel
import com.suhareb.su_pad.ui.attachments.dialog.AttachmentDialogViewModel
import com.suhareb.su_pad.ui.deleted.DeletedViewModel
import com.suhareb.su_pad.ui.editor.EditorViewModel
import com.suhareb.su_pad.ui.launcher.LauncherViewModel
import com.suhareb.su_pad.ui.main.MainViewModel
import com.suhareb.su_pad.ui.notebooks.ManageNotebooksViewModel
import com.suhareb.su_pad.ui.notebooks.dialog.NotebookDialogViewModel
import com.suhareb.su_pad.ui.reminders.EditReminderViewModel
import com.suhareb.su_pad.ui.search.SearchViewModel
import com.suhareb.su_pad.ui.settings.SettingsViewModel
import com.suhareb.su_pad.ui.sync.nextcloud.NextcloudViewModel
import com.suhareb.su_pad.ui.tags.TagsViewModel
import com.suhareb.su_pad.ui.tags.dialog.TagDialogViewModel

object UIModule {
    val uiModule = module {
        viewModelOf(::EditorViewModel)
        viewModelOf(::ActivityViewModel)
        viewModelOf(::ArchiveViewModel)
        viewModelOf(::TagsViewModel)
        viewModelOf(::TagDialogViewModel)
        viewModelOf(::NextcloudViewModel)
        viewModelOf(::SettingsViewModel)
        viewModelOf(::SearchViewModel)
        viewModelOf(::EditReminderViewModel)
        viewModelOf(::ManageNotebooksViewModel)
        viewModelOf(::NotebookDialogViewModel)
        viewModelOf(::MainViewModel)
        viewModel { LauncherViewModel(androidApplication(), get()) }
        viewModelOf(::DeletedViewModel)
        viewModelOf(::AttachmentDialogViewModel)
    }
}
