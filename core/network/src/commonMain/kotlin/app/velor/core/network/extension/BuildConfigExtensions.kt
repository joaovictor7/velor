package app.velor.core.network.extension

import app.velor.contract.auth.ClientPlatform
import app.velor.core.domain.model.buildconfig.BuildConfigModel

internal fun BuildConfigModel.toClientPlatform(): ClientPlatform =
    requireNotNull(ClientPlatform.fromHeader(platform)) { "Unsupported client platform: $platform" }
