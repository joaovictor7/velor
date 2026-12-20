package app.velor.shared.data.provider

import app.velor.core.domain.config.WebBuildConfig
import app.velor.core.domain.enums.BuildType
import app.velor.core.domain.enums.Flavor.Companion.getFlavor
import app.velor.core.domain.model.buildconfig.BuildConfigModel
import app.velor.core.domain.provider.BuildConfigProvider
import kotlin.js.ExperimentalWasmJsInterop

internal class WebBuildConfigProvider : BuildConfigProvider {

    override val buildConfig = BuildConfigModel(
        applicationId = WebBuildConfig.APPLICATION_ID,
        versionName = WebBuildConfig.VERSION_NAME,
        versionCode = WebBuildConfig.VERSION_CODE,
        buildType = if (WebBuildConfig.IS_DEBUG) BuildType.DEBUG else BuildType.RELEASE,
        flavor = WebBuildConfig.ENVIRONMENT.getFlavor(),
        platform = "web",
        osVersion = userAgent(),
    )
}

@OptIn(ExperimentalWasmJsInterop::class)
private fun userAgent(): String = js("navigator.userAgent")
