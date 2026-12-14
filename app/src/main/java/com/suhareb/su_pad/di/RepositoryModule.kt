package com.suhareb.su_pad.di

import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module
import com.suhareb.su_pad.data.repo.IdMappingRepository
import com.suhareb.su_pad.data.repo.NoteRepository
import com.suhareb.su_pad.data.repo.NoteRepositoryImpl
import com.suhareb.su_pad.data.repo.NotebookRepository
import com.suhareb.su_pad.data.repo.ReminderRepository
import com.suhareb.su_pad.data.repo.TagRepository

object RepositoryModule {

    val repoModule = module {
        includes(DatabaseModule.dbModule)

        singleOf(::NoteRepositoryImpl) bind NoteRepository::class
        singleOf(::ReminderRepository)
        singleOf(::NotebookRepository)
        singleOf(::TagRepository)
        singleOf(::IdMappingRepository)
    }
}
