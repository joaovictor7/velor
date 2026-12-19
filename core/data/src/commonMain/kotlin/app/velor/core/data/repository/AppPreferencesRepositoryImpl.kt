package app.velor.core.data.repository

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.velor.core.data.datasource.PreferenceDataSource
import app.velor.core.domain.enums.Theme
import app.velor.core.domain.repository.AppPreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged

internal class AppPreferencesRepositoryImpl(
    private val preferenceDataSource: PreferenceDataSource,
) : AppPreferencesRepository {

    override val theme: Flow<Theme> = preferenceDataSource
        .getData { Theme.getThemeByName(it[themeKey]) }
        .distinctUntilChanged()

    override val hideValues: Flow<Boolean> = preferenceDataSource
        .getData { it[hideValuesKey] ?: false }
        .distinctUntilChanged()

    override suspend fun setTheme(theme: Theme) {
        preferenceDataSource.setData(themeKey, theme.name)
    }

    override suspend fun setHideValues(hidden: Boolean) {
        preferenceDataSource.setData(hideValuesKey, hidden)
    }

    private companion object {
        val themeKey = stringPreferencesKey("app_theme")
        val hideValuesKey = booleanPreferencesKey("hide_values")
    }
}
