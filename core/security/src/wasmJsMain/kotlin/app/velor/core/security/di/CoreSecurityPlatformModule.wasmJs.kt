package app.velor.core.security.di

import app.velor.core.domain.provider.AppCheckTokenProvider
import app.velor.core.domain.provider.GoogleSignInSupport
import app.velor.core.domain.provider.NoAppCheckTokenProvider
import app.velor.core.security.biometric.BiometricAvailabilityProvider
import app.velor.core.security.biometric.UnsupportedBiometricAvailabilityProvider
import app.velor.core.security.google.WebGoogleConfig
import app.velor.core.security.google.WebGoogleSignInSupport
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

internal actual val coreSecurityPlatformModule: Module = module {
    single<AppCheckTokenProvider> { NoAppCheckTokenProvider }
    singleOf(::UnsupportedBiometricAvailabilityProvider) bind BiometricAvailabilityProvider::class
    singleOf(::WebGoogleConfig)
    singleOf(::WebGoogleSignInSupport) bind GoogleSignInSupport::class
}
