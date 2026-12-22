package modularization

import enums.Flavor
import org.gradle.api.Project
import org.gradle.api.provider.Provider

internal fun Project.appCheckRecaptchaSiteKey(flavor: Flavor): Provider<String> = when (flavor) {
    Flavor.DEVELOP ->
        optionalProperty("velor.appcheck.recaptchaSiteKey.dev", "VELOR_APPCHECK_RECAPTCHA_SITE_KEY_DEV")

    Flavor.PRODUCTION ->
        optionalProperty("velor.appcheck.recaptchaSiteKey.prod", "VELOR_APPCHECK_RECAPTCHA_SITE_KEY_PROD")
}
