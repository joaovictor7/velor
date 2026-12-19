package app.velor.core.auth.data.repository

import app.velor.core.auth.data.session.SecureStringStore
import app.velor.core.domain.model.auth.AccountNotices
import app.velor.core.domain.model.auth.PendingEmailChange
import app.velor.core.domain.repository.AccountNoticeRepository
import co.touchlab.kermit.Logger
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.coroutines.cancellation.CancellationException

internal class AccountNoticeRepositoryImpl(private val store: SecureStringStore) : AccountNoticeRepository {

    private val lock = Mutex()

    override suspend fun get(): AccountNotices = lock.withLock { read().toDomain() }

    override suspend fun savePendingEmailChange(change: PendingEmailChange) = update {
        it.copy(pendingUserId = change.userId, pendingEmail = change.newEmail)
    }

    override suspend fun clearPendingEmailChange() = update { it.copy(pendingUserId = null, pendingEmail = null) }

    override suspend fun markPasswordChanged() = update { it.copy(passwordChanged = true) }

    override suspend fun clearPasswordChanged() = update { it.copy(passwordChanged = false) }

    override suspend fun clear() = lock.withLock { runSafely("clear", Unit) { store.remove() } }

    private suspend fun update(change: (Stored) -> Stored) = lock.withLock {
        val next = change(read())
        runSafely("write", Unit) {
            if (next == Stored()) store.remove() else store.put(json.encodeToString(Stored.serializer(), next))
        }
    }

    private suspend fun read(): Stored = runSafely("read", Stored()) {
        store.get()?.let { json.decodeFromString(Stored.serializer(), it) } ?: Stored()
    }

    private suspend fun <T> runSafely(operation: String, fallback: T, block: suspend () -> T): T = try {
        block()
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        logger.e { "Account notices $operation failed: ${error::class.simpleName}" }
        fallback
    }

    @Serializable
    private data class Stored(
        val pendingUserId: String? = null,
        val pendingEmail: String? = null,
        val passwordChanged: Boolean = false,
    ) {
        fun toDomain() = AccountNotices(
            pendingEmailChange = if (pendingUserId != null && pendingEmail != null) {
                PendingEmailChange(pendingUserId, pendingEmail)
            } else {
                null
            },
            passwordChanged = passwordChanged,
        )

        override fun toString() = "Stored"
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
        val logger = Logger.withTag("AccountNotices")
    }
}
