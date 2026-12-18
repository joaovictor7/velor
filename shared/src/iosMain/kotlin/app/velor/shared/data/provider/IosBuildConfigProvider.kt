package app.velor.shared.data.provider

import app.velor.core.domain.enums.BuildType
import app.velor.core.domain.enums.Flavor
import app.velor.core.domain.enums.Flavor.Companion.getFlavor
import app.velor.core.domain.model.buildconfig.BuildConfigModel
import app.velor.core.domain.provider.BuildConfigProvider
import platform.Foundation.NSBundle
import platform.UIKit.UIDevice
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.Platform

internal class IosBuildConfigProvider : BuildConfigProvider {

    @OptIn(ExperimentalNativeApi::class)
    override val buildConfig = BuildConfigModel(
        applicationId = infoString("CFBundleIdentifier").orEmpty(),
        versionName = infoString("CFBundleShortVersionString").orEmpty(),
        versionCode = infoString("CFBundleVersion")?.toIntOrNull() ?: 0,
        buildType = if (Platform.isDebugBinary) BuildType.DEBUG else BuildType.RELEASE,
        flavor = infoString("VelorEnvironment")?.getFlavor() ?: Flavor.PRODUCTION,
        platform = "ios",
        osVersion = UIDevice.currentDevice.systemVersion,
        bffBaseUrl = infoString("VelorBffUrl").orEmpty(),
    )

    private fun infoString(key: String): String? =
        NSBundle.mainBundle.objectForInfoDictionaryKey(key) as? String
}
