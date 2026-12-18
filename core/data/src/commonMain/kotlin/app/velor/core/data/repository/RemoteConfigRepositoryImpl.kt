package app.velor.core.data.repository

import app.velor.core.data.datasource.RemoteConfigDataSource
import app.velor.core.domain.interfaces.RemoteConfig
import app.velor.core.domain.repository.RemoteConfigRepository

internal class RemoteConfigRepositoryImpl(
    private val remoteConfigDataSource: RemoteConfigDataSource
) : RemoteConfigRepository {

    override fun getString(remoteConfig: RemoteConfig) =
        remoteConfigDataSource.getString(remoteConfig.key)

    override fun getBoolean(remoteConfig: RemoteConfig) =
        remoteConfigDataSource.getBoolean(remoteConfig.key)

    override fun getLong(remoteConfig: RemoteConfig) =
        remoteConfigDataSource.getLong(remoteConfig.key)

    override fun getDouble(remoteConfig: RemoteConfig) =
        remoteConfigDataSource.getDouble(remoteConfig.key)

    override suspend fun fetch() {
        remoteConfigDataSource.fetch()
    }
}