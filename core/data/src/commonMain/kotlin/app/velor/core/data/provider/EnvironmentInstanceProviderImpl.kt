package app.velor.core.data.provider

import app.velor.core.domain.enums.Flavor
import app.velor.core.domain.provider.BuildConfigProvider

internal class EnvironmentInstanceProviderImpl(
    private val buildConfigProvider: BuildConfigProvider
) : EnvironmentInstanceProvider {

    override fun <Instance> getInstance(instance: Instance, fakeInstance: Instance) =
        if (buildConfigProvider.buildConfig.flavor == Flavor.DEVELOP) fakeInstance else instance
}
