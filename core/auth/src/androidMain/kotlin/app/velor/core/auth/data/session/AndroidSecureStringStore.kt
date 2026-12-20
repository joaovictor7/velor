package app.velor.core.auth.data.session

import android.content.Context
import app.velor.core.security.provider.CipherProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class AndroidSecureStringStore(
    context: Context,
    private val cipherProvider: CipherProvider,
    preferencesName: String = PREFERENCES_NAME,
    private val key: String = KEY,
) : SecureStringStore {

    private val preferences = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)

    override val isPersistent = true

    override suspend fun get(): String? = withContext(Dispatchers.IO) {
        val encrypted = preferences.getString(key, null) ?: return@withContext null
        val decrypted = runCatching { cipherProvider.decrypt(encrypted) }.getOrNull()
        if (decrypted.isNullOrEmpty()) {
            remove()
            return@withContext null
        }
        decrypted
    }

    override suspend fun put(value: String) {
        withContext(Dispatchers.IO) {
            check(preferences.edit().putString(key, cipherProvider.encrypt(value)).commit()) {
                "Could not persist the session"
            }
        }
    }

    override suspend fun remove() {
        withContext(Dispatchers.IO) {
            check(preferences.edit().remove(key).commit()) { "Could not remove the session" }
        }
    }

    companion object {
        const val PREFERENCES_NAME = "velor_session"
        const val KEY = "session"
    }
}
