package app.velor.core.data.database

import android.content.Context

internal class SharedPreferencesKeyBlobStore(context: Context) : KeyBlobStore {

    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun get(name: String): String? = preferences.getString(name, null)

    override fun put(name: String, value: String): Boolean = preferences.edit().putString(name, value).commit()

    override fun remove(name: String): Boolean = preferences.edit().remove(name).commit()

    override fun names(): Set<String> = preferences.all.keys.toSet()

    private companion object {
        const val PREFERENCES_NAME = "velor_database_keys"
    }
}
