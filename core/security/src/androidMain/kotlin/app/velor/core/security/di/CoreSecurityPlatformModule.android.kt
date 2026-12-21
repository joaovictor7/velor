package app.velor.core.security.di

import app.velor.core.domain.provider.AppCheckTokenProvider
import app.velor.core.domain.provider.GoogleSignInSupport
import app.velor.core.security.appcheck.AndroidAppCheckTokenProvider
import app.velor.core.security.appcheck.FirebaseAppCheckTokenSource
import app.velor.core.security.biometric.BiometricAvailabilityProvider
import app.velor.core.security.google.AndroidGoogleSignInSupport
import app.velor.core.security.provider.BiometricAvailabilityProviderImpl
import app.velor.core.security.provider.CipherProvider
import app.velor.core.security.provider.CipherProviderImpl
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module

const val DATABASE_CIPHER_QUALIFIER = "database_cipher"
private const val SESSION_KEY_ALIAS = "aes_key_alias"
private const val DATABASE_KEY_ALIAS = "velor_database_key_alias"

internal actual val coreSecurityPlatformModule: Module = module {
    single<CipherProvider> { CipherProviderImpl(SESSION_KEY_ALIAS) }
    single<CipherProvider>(named(DATABASE_CIPHER_QUALIFIER)) { CipherProviderImpl(DATABASE_KEY_ALIAS) }
    singleOf(::BiometricAvailabilityProviderImpl) bind BiometricAvailabilityProvider::class
    singleOf(::AndroidGoogleSignInSupport) bind GoogleSignInSupport::class
    single<AppCheckTokenProvider> {
        val source = FirebaseAppCheckTokenSource {
            getOrNull<AppCheckProviderFactory>() ?: PlayIntegrityAppCheckProviderFactory.getInstance()
        }
        AndroidAppCheckTokenProvider(get(), source)
    }
}
