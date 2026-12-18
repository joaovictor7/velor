package app.velor.core.data.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.core.okio.WebLocalStorage
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferencesSerializer

internal fun createAppPreferencesDataStore(): DataStore<Preferences> =
    PreferenceDataStoreFactory.create(
        storage = WebLocalStorage(PreferencesSerializer, APP_PREFERENCES_FILE),
        corruptionHandler = appPreferencesCorruptionHandler(),
    )
