package app.velor.core.auth.di

import app.velor.core.auth.data.session.InMemorySecureStringStore
import app.velor.core.auth.data.session.SecureStringStore
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

internal actual val coreAuthPlatformModule: Module = module {
    singleOf(::InMemorySecureStringStore) bind SecureStringStore::class
}
