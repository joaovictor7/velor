package modularization

import enums.Flavor
import org.gradle.api.Project
import org.gradle.api.provider.Provider

internal const val DEFAULT_DEVELOP_BFF_URL = "http://localhost:8080"

internal fun Project.bffBaseUrl(flavor: Flavor): Provider<String> = when (flavor) {
    Flavor.DEVELOP -> optionalProperty("velor.bff.devUrl", "VELOR_BFF_DEV_URL").orElse(DEFAULT_DEVELOP_BFF_URL)
    Flavor.PRODUCTION -> optionalProperty("velor.bff.prodUrl", "VELOR_BFF_PROD_URL").orElse("")
}

internal fun Project.bffProductionSyncUrl(): Provider<String> =
    optionalProperty("velor.bff.prodSyncUrl", "VELOR_BFF_PROD_SYNC_URL").orElse("")
