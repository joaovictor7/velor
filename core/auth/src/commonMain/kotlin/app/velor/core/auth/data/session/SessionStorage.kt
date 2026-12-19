package app.velor.core.auth.data.session

import co.touchlab.kermit.Logger
import kotlinx.serialization.json.Json
import kotlin.coroutines.cancellation.CancellationException

internal class SessionStorage(private val store: SecureStringStore) {

    val persistsRefreshToken get() = store.isPersistent

    suspend fun read(): StoredSession? = runSafely("read", null) {
        store.get()?.let { json.decodeFromString(StoredSession.serializer(), it) }
    }

    suspend fun write(session: StoredSession) {
        runSafely("write", Unit) { store.put(json.encodeToString(StoredSession.serializer(), session)) }
    }

    suspend fun clear() {
        runSafely("clear", Unit) { store.remove() }
    }

    private suspend fun <T> runSafely(operation: String, fallback: T, block: suspend () -> T): T = try {
        block()
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        logger.e { "Session storage $operation failed: ${error::class.simpleName}" }
        fallback
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
        val logger = Logger.withTag("SessionStorage")
    }
}
