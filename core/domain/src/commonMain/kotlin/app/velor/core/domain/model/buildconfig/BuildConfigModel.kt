package app.velor.core.domain.model.buildconfig

import app.velor.core.domain.enums.BuildType
import app.velor.core.domain.enums.Flavor

data class BuildConfigModel(
    val applicationId: String,
    val versionName: String,
    val versionCode: Int,
    val buildType: BuildType,
    val flavor: Flavor,
    val platform: String,
    val osVersion: String,
    val bffBaseUrl: String = "",
) {
    val isRelease get() = buildType == BuildType.RELEASE
    val isDevelop get() = flavor == Flavor.DEVELOP
    val isProduction get() = flavor == Flavor.PRODUCTION
    val fullyVersion get() = versionName + versionCode
}