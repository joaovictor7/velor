package app.velor.core.security.di

import app.velor.core.common.provider.FirebasePreconfiguration
import app.velor.core.domain.provider.AppCheckTokenProvider
import app.velor.core.domain.provider.GoogleSignInSupport
import app.velor.core.security.appcheck.AppCheckTokenProviderImpl
import app.velor.core.security.appcheck.IosAppCheckPreconfiguration
import app.velor.core.security.appcheck.IosAppCheckTokenSource
import app.velor.core.security.biometric.BiometricAvailabilityProvider
import app.velor.core.security.biometric.IosBiometricAvailabilityProvider
import app.velor.core.security.google.IosGoogleSignInConfigProvider
import app.velor.core.security.google.IosGoogleSignInSupport
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

internal actual val coreSecurityPlatformModule: Module = module {
    single<FirebasePreconfiguration> { IosAppCheckPreconfiguration(get()) }
    single<AppCheckTokenProvider> { AppCheckTokenProviderImpl(get(), IosAppCheckTokenSource()) }
    singleOf(::IosBiometricAvailabilityProvider) bind BiometricAvailabilityProvider::class
    singleOf(::IosGoogleSignInConfigProvider)
    singleOf(::IosGoogleSignInSupport) bind GoogleSignInSupport::class
}
