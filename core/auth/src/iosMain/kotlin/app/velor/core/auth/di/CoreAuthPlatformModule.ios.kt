package app.velor.core.auth.di

import app.velor.core.auth.data.session.KeychainSecureStringStore
import app.velor.core.auth.data.session.SecureStringStore
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module

internal actual val coreAuthPlatformModule: Module = module {
    single { KeychainSecureStringStore() } bind SecureStringStore::class
    single<SecureStringStore>(named(LAST_ACCESS_STORE)) {
        KeychainSecureStringStore(
            service = KeychainSecureStringStore.LAST_ACCESS_SERVICE,
            account = KeychainSecureStringStore.LAST_ACCESS_ACCOUNT,
            firstLaunchKey = KeychainSecureStringStore.LAST_ACCESS_FIRST_LAUNCH_KEY,
        )
    }
    single<SecureStringStore>(named(NOTICES_STORE)) {
        KeychainSecureStringStore(
            service = KeychainSecureStringStore.NOTICES_SERVICE,
            account = KeychainSecureStringStore.NOTICES_ACCOUNT,
            firstLaunchKey = KeychainSecureStringStore.NOTICES_FIRST_LAUNCH_KEY,
        )
    }
}
