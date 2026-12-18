package modularization

import appconfig.AppConfig
import org.gradle.api.Project
import org.gradle.api.provider.Provider

internal fun Project.velorVersionName(): Provider<String> =
    optionalProperty("velor.versionName", "VELOR_VERSION_NAME").orElse(AppConfig.NAME_VERSION)

internal fun Project.velorVersionCode(): Provider<Int> =
    optionalProperty("velor.versionCode", "VELOR_VERSION_CODE").map { it.toInt() }.orElse(AppConfig.CODE_VERSION)
