package app.velor.core.data.repository

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import app.velor.core.data.datasource.PreferenceDataSource
import app.velor.core.domain.config.EnvironmentConfig
import app.velor.core.domain.model.bff.BffOverrideResult
import app.velor.core.domain.provider.BuildConfigProvider
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.domain.util.BffBaseUrl
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf

internal class BffEndpointRepositoryImpl(
    private val preferenceDataSource: PreferenceDataSource,
    buildConfigProvider: BuildConfigProvider,
) : BffEndpointRepository {

    private val defaultUrl =
        BffBaseUrl.normalize(EnvironmentConfig.bffUrl(buildConfigProvider.buildConfig.flavor)).orEmpty()

    override val isOverrideAllowed = buildConfigProvider.buildConfig.isDevelop

    override val baseUrl: Flow<String> =
        if (isOverrideAllowed) {
            preferenceDataSource.getData { it.overrideUrl() ?: defaultUrl }.distinctUntilChanged()
        } else {
            flowOf(defaultUrl)
        }

    override suspend fun getBaseUrl() = baseUrl.first()

    override suspend fun getOverride(): String? =
        if (isOverrideAllowed) preferenceDataSource.getData { it.overrideUrl() }.first() else null

    override suspend fun setOverride(url: String): BffOverrideResult {
        if (!isOverrideAllowed) return BffOverrideResult.NotAllowed
        val normalized = BffBaseUrl.normalize(url) ?: return BffOverrideResult.InvalidUrl
        preferenceDataSource.setData(OVERRIDE_KEY, normalized)
        return BffOverrideResult.Saved(normalized)
    }

    override suspend fun clearOverride() {
        if (isOverrideAllowed) preferenceDataSource.setData(OVERRIDE_KEY, "")
    }

    private fun Preferences.overrideUrl() = this[OVERRIDE_KEY]?.let(BffBaseUrl::normalize)

    private companion object {
        val OVERRIDE_KEY = stringPreferencesKey("bff_base_url_override")
    }
}
