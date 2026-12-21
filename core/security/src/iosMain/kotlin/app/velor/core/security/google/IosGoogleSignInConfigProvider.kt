package app.velor.core.security.google

import app.velor.core.domain.config.EnvironmentConfig
import app.velor.core.domain.provider.BuildConfigProvider

internal class IosGoogleSignInConfigProvider(private val buildConfigProvider: BuildConfigProvider) {

    val config: IosGoogleSignInConfig? by lazy {
        resolveGoogleSignInConfig(
            clientId = bundledGoogleClientId(),
            serverClientId = EnvironmentConfig.googleWebClientId(buildConfigProvider.buildConfig.flavor),
            urlSchemes = bundledUrlSchemes(),
        )
    }
}
