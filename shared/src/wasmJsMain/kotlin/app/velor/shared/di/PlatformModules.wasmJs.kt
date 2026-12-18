package app.velor.shared.di

import app.velor.core.domain.provider.BuildConfigProvider
import app.velor.shared.data.provider.WebBuildConfigProvider
import org.koin.core.module.Module
import org.koin.dsl.module

actual val platformModules: List<Module> = listOf(
    module { single<BuildConfigProvider> { WebBuildConfigProvider() } },
)
