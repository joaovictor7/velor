package app.velor.core.security.di

import app.velor.core.security.biometric.BiometricAvailabilityProvider
import app.velor.core.security.biometric.IosBiometricAvailabilityProvider
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

internal actual val coreSecurityPlatformModule: Module = module {
    singleOf(::IosBiometricAvailabilityProvider) bind BiometricAvailabilityProvider::class
}
