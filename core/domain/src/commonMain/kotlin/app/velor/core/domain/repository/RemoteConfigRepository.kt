package app.velor.core.domain.repository

import app.velor.core.domain.interfaces.RemoteConfig

interface RemoteConfigRepository {
    fun getString(remoteConfig: RemoteConfig): String
    fun getBoolean(remoteConfig: RemoteConfig): Boolean
    fun getLong(remoteConfig: RemoteConfig): Long
    fun getDouble(remoteConfig: RemoteConfig): Double
    suspend fun fetch()
}