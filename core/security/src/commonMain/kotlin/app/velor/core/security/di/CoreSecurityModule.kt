package app.velor.core.security.di

import org.koin.core.module.Module
import org.koin.dsl.module

internal expect val coreSecurityPlatformModule: Module

val coreSecurityModule = module {
    includes(coreSecurityPlatformModule)
}
