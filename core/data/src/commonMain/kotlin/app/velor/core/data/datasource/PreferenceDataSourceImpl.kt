package app.velor.core.data.datasource

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.map

internal class PreferenceDataSourceImpl(
    private val dataStore: DataStore<Preferences>
) : PreferenceDataSource {
    override suspend fun <T> setData(key: Preferences.Key<T>, value: T) {
        dataStore.edit { preferences ->
            preferences[key] = value
        }
    }

    override suspend fun <T> removeData(key: Preferences.Key<T>) {
        dataStore.edit { preferences -> preferences.remove(key) }
    }

    override fun <T> getData(onGetValue: (Preferences) -> T) = dataStore.data.map {
        onGetValue.invoke(it)
    }
}
