package app.velor.core.auth.data.session

import android.content.Context
import app.velor.core.security.provider.CipherProvider

internal class AndroidSecureStringStore(
    context: Context,
    private val cipherProvider: CipherProvider,
) : SecureStringStore {

    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override val isPersistent = true

    override fun get(): String? {
        val encrypted = preferences.getString(KEY, null) ?: return null
        val decrypted = runCatching { cipherProvider.decrypt(encrypted) }.getOrNull()
        if (decrypted.isNullOrEmpty()) {
            remove()
            return null
        }
        return decrypted
    }

    override fun put(value: String) {
        preferences.edit().putString(KEY, cipherProvider.encrypt(value)).apply()
    }

    override fun remove() {
        preferences.edit().remove(KEY).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "velor_session"
        const val KEY = "session"
    }
}
