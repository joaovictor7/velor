package app.velor.core.auth.di

import app.velor.core.auth.data.session.DiscardingSecureStringStore
import app.velor.core.auth.data.session.InMemorySecureStringStore
import app.velor.core.auth.data.session.LocalStorageTabStore
import app.velor.core.auth.data.session.SecureStringStore
import app.velor.core.auth.data.session.TabSession
import app.velor.core.auth.data.session.TabSharedStore
import app.velor.core.auth.data.session.UnsentChanges
import app.velor.core.domain.finance.repository.SyncLocalStore
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module

internal actual val coreAuthPlatformModule: Module = module {
    singleOf(::InMemorySecureStringStore) bind SecureStringStore::class
    single<SecureStringStore>(named(LAST_ACCESS_STORE)) { DiscardingSecureStringStore() }
    single<SecureStringStore>(named(NOTICES_STORE)) { InMemorySecureStringStore() }
    singleOf(::LocalStorageTabStore) bind TabSharedStore::class
    singleOf(::TabSession)
    single { UnsentChanges(get<SyncLocalStore>().observePendingCount()) }
}
