package com.suhareb.su_pad.di

import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module
import com.suhareb.su_pad.data.sync.nextcloud.NextcloudAPIProvider
import com.suhareb.su_pad.data.sync.nextcloud.ValidateNextcloud

object NextcloudModule {
    val nextcloudModule = module {
        singleOf(::NextcloudAPIProvider)
        singleOf(::ValidateNextcloud)
    }
}
