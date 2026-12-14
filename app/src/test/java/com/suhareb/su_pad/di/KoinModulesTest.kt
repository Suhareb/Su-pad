package com.suhareb.su_pad.di

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.work.WorkerParameters
import kotlinx.coroutines.CoroutineScope
import org.junit.Test
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.test.KoinTest
import org.koin.test.verify.definition
import org.koin.test.verify.injectedParameters
import org.koin.test.verify.verify

class KoinModulesTest : KoinTest {

    @OptIn(KoinExperimentalAPI::class)
    @Test
    fun testAllModules() {
        val allModules = module {
            includes(
                MarkwonModule.markwonModule,
                NextcloudModule.nextcloudModule,
                PreferencesModule.prefModule,
                RepositoryModule.repoModule,
                UIModule.uiModule,
                UtilModule.utilModule,
                SyncModule.syncModule,
            )
        }
        allModules.verify(
            extraTypes = listOf(
                Context::class,
                Application::class,
                WorkerParameters::class,
                SharedPreferences::class,
                CoroutineScope::class,
                kotlin.coroutines.CoroutineContext::class,
                SyncScope::class,
            ),
            injections = injectedParameters(
                definition<com.suhareb.su_pad.ui.launcher.LauncherViewModel>(
                    Application::class
                ),
                definition<com.suhareb.su_pad.components.workers.BinCleaningWorker>(
                    Context::class,
                    WorkerParameters::class
                ),
                definition<com.suhareb.su_pad.components.workers.SyncWorker>(
                    Context::class,
                    WorkerParameters::class
                ),
                definition<com.suhareb.su_pad.components.workers.AutoBackupWorker>(
                    Context::class,
                    WorkerParameters::class
                ),
                definition<com.suhareb.su_pad.components.workers.UpdateCheckWorker>(
                    Context::class,
                    WorkerParameters::class
                )
            )
        )
    }
}
