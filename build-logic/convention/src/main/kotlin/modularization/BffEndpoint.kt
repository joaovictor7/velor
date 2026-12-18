package modularization

import enums.Flavor
import org.gradle.api.Project
import org.gradle.api.provider.Provider

internal fun Project.bffBaseUrl(flavor: Flavor, developDefault: String): Provider<String> = when (flavor) {
    Flavor.DEVELOP -> optionalProperty("velor.bff.devUrl", "VELOR_BFF_DEV_URL").orElse(developDefault)
    Flavor.PRODUCTION -> optionalProperty("velor.bff.prodUrl", "VELOR_BFF_PROD_URL").orElse("")
}

internal fun String.toBuildConfigLiteral(): String =
    "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""
