package app.velor.core.auth.data.session

import kotlinx.serialization.json.Json

internal class SessionStorage(private val store: SecureStringStore) {

    val persistsRefreshToken get() = store.isPersistent

    fun read(): StoredSession? = store.get()?.let { raw ->
        runCatching { json.decodeFromString(StoredSession.serializer(), raw) }.getOrNull()
    }

    fun write(session: StoredSession) {
        store.put(json.encodeToString(StoredSession.serializer(), session))
    }

    fun clear() {
        store.remove()
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}
