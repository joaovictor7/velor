package app.velor.core.security.google

import app.velor.core.domain.config.EnvironmentConfig
import app.velor.core.domain.provider.BuildConfigProvider
import app.velor.core.domain.provider.GoogleSignInSupport
import kotlin.coroutines.cancellation.CancellationException

internal class WebGoogleConfig(buildConfigProvider: BuildConfigProvider) {
    val clientId: String? = EnvironmentConfig.googleWebClientId(buildConfigProvider.buildConfig.flavor)
        ?.takeIf { it.isNotBlank() }
}

internal class WebGoogleSignInSupport(private val config: WebGoogleConfig) : GoogleSignInSupport {

    override val isAvailable: Boolean get() = config.clientId != null

    override suspend fun clearCredentialState() {
        try {
            if (GoogleIdentity.isReady) GoogleIdentity.disableAutoSelect()
        } catch (error: CancellationException) {
            throw error
        } catch (ignored: Throwable) {
        }
    }
}
