package app.velor.core.data.datastore

import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences

internal const val APP_PREFERENCES_QUALIFIER = "app_preferences"
internal const val APP_PREFERENCES_DATA_STORE = "app_preferences_data_store"
internal const val APP_PREFERENCES_FILE = "$APP_PREFERENCES_DATA_STORE.preferences_pb"

internal fun appPreferencesCorruptionHandler(): ReplaceFileCorruptionHandler<Preferences> =
    ReplaceFileCorruptionHandler { emptyPreferences() }
