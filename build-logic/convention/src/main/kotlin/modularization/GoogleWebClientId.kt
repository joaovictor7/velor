package modularization

import enums.Flavor
import org.gradle.api.Project
import org.gradle.api.provider.Provider

internal fun Project.googleWebClientId(flavor: Flavor): Provider<String> = when (flavor) {
    Flavor.DEVELOP -> optionalProperty("velor.google.webClientId.dev", "VELOR_GOOGLE_WEB_CLIENT_ID_DEV")
    Flavor.PRODUCTION -> optionalProperty("velor.google.webClientId.prod", "VELOR_GOOGLE_WEB_CLIENT_ID_PROD")
}
