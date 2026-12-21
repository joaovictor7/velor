package modularization

import enums.Flavor
import org.gradle.api.Project
import org.gradle.api.provider.Provider

internal const val DEFAULT_DEVELOP_LEGAL_VERSION = "dev-1"
internal const val DEFAULT_PRODUCTION_LEGAL_VERSION = "2026-01"

internal fun Project.termsVersion(flavor: Flavor): Provider<String> = when (flavor) {
    Flavor.DEVELOP ->
        optionalProperty("velor.legal.termsVersion.dev", "VELOR_LEGAL_TERMS_VERSION_DEV")
            .orElse(DEFAULT_DEVELOP_LEGAL_VERSION)
    Flavor.PRODUCTION ->
        optionalProperty("velor.legal.termsVersion.prod", "VELOR_LEGAL_TERMS_VERSION_PROD")
            .orElse(DEFAULT_PRODUCTION_LEGAL_VERSION)
}

internal fun Project.privacyVersion(flavor: Flavor): Provider<String> = when (flavor) {
    Flavor.DEVELOP ->
        optionalProperty("velor.legal.privacyVersion.dev", "VELOR_LEGAL_PRIVACY_VERSION_DEV")
            .orElse(DEFAULT_DEVELOP_LEGAL_VERSION)
    Flavor.PRODUCTION ->
        optionalProperty("velor.legal.privacyVersion.prod", "VELOR_LEGAL_PRIVACY_VERSION_PROD")
            .orElse(DEFAULT_PRODUCTION_LEGAL_VERSION)
}

internal fun Project.termsUrl(flavor: Flavor): Provider<String> = when (flavor) {
    Flavor.DEVELOP -> optionalProperty("velor.legal.termsUrl.dev", "VELOR_LEGAL_TERMS_URL_DEV")
    Flavor.PRODUCTION -> optionalProperty("velor.legal.termsUrl.prod", "VELOR_LEGAL_TERMS_URL_PROD")
}

internal fun Project.privacyUrl(flavor: Flavor): Provider<String> = when (flavor) {
    Flavor.DEVELOP -> optionalProperty("velor.legal.privacyUrl.dev", "VELOR_LEGAL_PRIVACY_URL_DEV")
    Flavor.PRODUCTION -> optionalProperty("velor.legal.privacyUrl.prod", "VELOR_LEGAL_PRIVACY_URL_PROD")
}
