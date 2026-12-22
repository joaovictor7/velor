package app.velor.core.security.di

import org.koin.core.module.Module
import org.koin.dsl.module

internal expect val coreSecurityPlatformModule: Module

/** On Android, requires a `FirebaseAvailability` in the same Koin graph, which `coreDataModule` provides. */
val coreSecurityModule = module {
    includes(coreSecurityPlatformModule)
}
