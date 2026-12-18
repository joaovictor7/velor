package app.velor.core.data.datasource

import app.velor.core.domain.provider.BuildConfigProvider
import dev.gitlive.firebase.remoteconfig.FirebaseRemoteConfig
import kotlin.time.Duration

internal class RemoteConfigDataSource(
    private val firebaseRemoteConfig: FirebaseRemoteConfig,
    private val buildConfigProvider: BuildConfigProvider,
) {

    fun getString(key: String) = firebaseRemoteConfig.getValue(key).asString()

    fun getBoolean(key: String) = firebaseRemoteConfig.getValue(key).asBoolean()

    fun getLong(key: String) = firebaseRemoteConfig.getValue(key).asLong()

    fun getDouble(key: String) = firebaseRemoteConfig.getValue(key).asDouble()

    suspend fun fetch() {
        if (!buildConfigProvider.buildConfig.isProduction) {
            firebaseRemoteConfig.settings { minimumFetchInterval = Duration.ZERO }
        }
        firebaseRemoteConfig.fetchAndActivate()
    }
}
