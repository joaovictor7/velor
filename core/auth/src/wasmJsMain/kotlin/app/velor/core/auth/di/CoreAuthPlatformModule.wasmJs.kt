package app.velor.core.auth.di

import app.velor.core.auth.data.session.InMemorySecureStringStore
import app.velor.core.auth.data.session.SecureStringStore
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module

internal actual val coreAuthPlatformModule: Module = module {
    singleOf(::InMemorySecureStringStore) bind SecureStringStore::class
    single<SecureStringStore>(named(LAST_ACCESS_STORE)) { InMemorySecureStringStore() }
    single<SecureStringStore>(named(NOTICES_STORE)) { InMemorySecureStringStore() }
}
