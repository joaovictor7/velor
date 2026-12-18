package app.velor.core.domain.provider

import app.velor.core.domain.model.buildconfig.BuildConfigModel

interface BuildConfigProvider {
    val buildConfig: BuildConfigModel
}