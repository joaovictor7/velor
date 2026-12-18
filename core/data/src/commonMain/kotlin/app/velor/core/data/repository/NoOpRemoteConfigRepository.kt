package app.velor.core.data.repository

import app.velor.core.domain.interfaces.RemoteConfig
import app.velor.core.domain.repository.RemoteConfigRepository

internal class NoOpRemoteConfigRepository : RemoteConfigRepository {

    override fun getString(remoteConfig: RemoteConfig) = ""

    override fun getBoolean(remoteConfig: RemoteConfig) = false

    override fun getLong(remoteConfig: RemoteConfig) = 0L

    override fun getDouble(remoteConfig: RemoteConfig) = 0.0

    override suspend fun fetch() = Unit
}
