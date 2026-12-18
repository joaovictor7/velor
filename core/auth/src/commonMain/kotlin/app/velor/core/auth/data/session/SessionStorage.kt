package app.velor.core.auth.data.session

import co.touchlab.kermit.Logger
import kotlinx.serialization.json.Json

internal class SessionStorage(private val store: SecureStringStore) {

    val persistsRefreshToken get() = store.isPersistent

    fun read(): StoredSession? = try {
        store.get()?.let { json.decodeFromString(StoredSession.serializer(), it) }
    } catch (error: Exception) {
        logFailure("read", error)
        null
    }

    fun write(session: StoredSession) {
        try {
            store.put(json.encodeToString(StoredSession.serializer(), session))
        } catch (error: Exception) {
            logFailure("write", error)
        }
    }

    fun clear() {
        try {
            store.remove()
        } catch (error: Exception) {
            logFailure("clear", error)
        }
    }

    private fun logFailure(operation: String, error: Exception) {
        logger.e { "Session storage $operation failed: ${error::class.simpleName}" }
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
        val logger = Logger.withTag("SessionStorage")
    }
}
