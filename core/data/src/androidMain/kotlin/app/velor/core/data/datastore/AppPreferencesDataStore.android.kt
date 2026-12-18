package app.velor.core.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import okio.Path.Companion.toPath
import java.io.File

internal fun createAppPreferencesDataStore(context: Context): DataStore<Preferences> =
    PreferenceDataStoreFactory.createWithPath(
        corruptionHandler = appPreferencesCorruptionHandler(),
        produceFile = {
            File(context.filesDir, "datastore/$APP_PREFERENCES_FILE").absolutePath.toPath()
        }
    )
