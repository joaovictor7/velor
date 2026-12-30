package app.velor.core.domain.finance.repository

import app.velor.core.domain.finance.model.AlertPreferences
import app.velor.core.domain.finance.model.AlertType
import kotlinx.coroutines.flow.Flow

interface AlertPreferencesRepository {
    val preferences: Flow<AlertPreferences>

    val explanationShown: Flow<Boolean>

    suspend fun markExplanationShown()

    suspend fun setEnabled(type: AlertType, enabled: Boolean)

    suspend fun setHour(hour: Int)
}
