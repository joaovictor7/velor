package app.velor.data.provider

import android.os.Build
import app.velor.BuildConfig
import app.velor.core.domain.enums.BuildType.Companion.getBuildType
import app.velor.core.domain.enums.Flavor.Companion.getFlavor
import app.velor.core.domain.model.buildconfig.BuildConfigModel
import app.velor.core.domain.provider.BuildConfigProvider

internal class BuildConfigProviderImpl : BuildConfigProvider {

    override val buildConfig = BuildConfigModel(
        applicationId = BuildConfig.APPLICATION_ID,
        versionName = BuildConfig.VERSION_NAME,
        versionCode = BuildConfig.VERSION_CODE,
        buildType = BuildConfig.BUILD_TYPE.getBuildType(),
        flavor = BuildConfig.FLAVOR.getFlavor(),
        platform = "android",
        osVersion = Build.VERSION.SDK_INT.toString(),
        bffBaseUrl = BuildConfig.BFF_URL,
    )
}