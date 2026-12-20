package app.velor.core.data.datasource

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.flow.Flow

interface PreferenceDataSource {

    suspend fun <T> setData(key: Preferences.Key<T>, value: T)

    suspend fun <T> removeData(key: Preferences.Key<T>)

    /** Reads and writes in one atomic edit, so no other write slips between the read and the change. */
    suspend fun <T> update(block: (MutablePreferences) -> T): T

    fun <T> getData(onGetValue: (Preferences) -> T): Flow<T>
}