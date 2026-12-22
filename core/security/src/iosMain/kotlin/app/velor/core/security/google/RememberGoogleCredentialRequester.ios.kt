package app.velor.core.security.google

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.velor.core.domain.provider.GoogleCredentialRequester
import org.koin.compose.koinInject

@Composable
actual fun rememberGoogleCredentialRequester(): GoogleCredentialRequester {
    val configProvider = koinInject<IosGoogleSignInConfigProvider>()
    return remember(configProvider) {
        configProvider.config?.let(::IosGoogleCredentialRequester) ?: UnavailableGoogleCredentialRequester
    }
}
