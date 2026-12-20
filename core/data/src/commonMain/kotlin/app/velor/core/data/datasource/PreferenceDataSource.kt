package app.velor.core.data.datasource

import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.flow.Flow

interface PreferenceDataSource {

    suspend fun <T> setData(key: Preferences.Key<T>, value: T)

    suspend fun <T> removeData(key: Preferences.Key<T>)

    fun <T> getData(onGetValue: (Preferences) -> T): Flow<T>
}