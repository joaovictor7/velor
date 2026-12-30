package app.velor.core.data.repository

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import app.velor.core.data.datasource.PreferenceDataSource
import app.velor.core.domain.finance.model.AlertPreferences
import app.velor.core.domain.finance.model.AlertType
import app.velor.core.domain.finance.repository.AlertPreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged

internal class AlertPreferencesRepositoryImpl(
    private val preferenceDataSource: PreferenceDataSource,
) : AlertPreferencesRepository {

    override val preferences: Flow<AlertPreferences> = preferenceDataSource
        .getData { stored ->
            AlertPreferences(
                hour = (stored[hourKey] ?: AlertPreferences.DEFAULT_HOUR).coerceIn(AlertPreferences.HOURS),
                disabledTypes = AlertType.entries.filterTo(mutableSetOf()) { stored[enabledKey(it)] == false },
            )
        }
        .distinctUntilChanged()

    override val explanationShown: Flow<Boolean> = preferenceDataSource
        .getData { it[explanationShownKey] ?: false }
        .distinctUntilChanged()

    override suspend fun markExplanationShown() {
        preferenceDataSource.setData(explanationShownKey, true)
    }

    override suspend fun setEnabled(type: AlertType, enabled: Boolean) {
        preferenceDataSource.setData(enabledKey(type), enabled)
    }

    override suspend fun setHour(hour: Int) {
        preferenceDataSource.setData(hourKey, hour.coerceIn(AlertPreferences.HOURS))
    }

    private fun enabledKey(type: AlertType) = booleanPreferencesKey("alert_enabled_${type.name.lowercase()}")

    private companion object {
        val hourKey = intPreferencesKey("alert_hour")
        val explanationShownKey = booleanPreferencesKey("alert_explanation_shown")
    }
}
