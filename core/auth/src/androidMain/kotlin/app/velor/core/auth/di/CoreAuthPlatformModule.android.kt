package app.velor.core.auth.di

import app.velor.core.auth.data.session.AndroidSecureStringStore
import app.velor.core.auth.data.session.SecureStringStore
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module

internal actual val coreAuthPlatformModule: Module = module {
    single { AndroidSecureStringStore(get(), get()) } bind SecureStringStore::class
    single<SecureStringStore>(named(LAST_ACCESS_STORE)) {
        AndroidSecureStringStore(get(), get(), preferencesName = "velor_last_access", key = "snapshot")
    }
    single<SecureStringStore>(named(NOTICES_STORE)) {
        AndroidSecureStringStore(get(), get(), preferencesName = "velor_account_notices", key = "notices")
    }
}
