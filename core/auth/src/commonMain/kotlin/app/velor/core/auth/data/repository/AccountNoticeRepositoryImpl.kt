package app.velor.core.auth.data.repository

import app.velor.core.auth.data.session.SecureStringStore
import app.velor.core.domain.model.auth.AccountNotices
import app.velor.core.domain.model.auth.DeletionRequest
import app.velor.core.domain.model.auth.DeletionStage
import app.velor.core.domain.model.auth.PendingEmailChange
import app.velor.core.domain.repository.AccountNoticeRepository
import co.touchlab.kermit.Logger
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

internal class AccountNoticeRepositoryImpl(
    private val store: SecureStringStore,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) : AccountNoticeRepository {

    private val lock = Mutex()

    override suspend fun get(): AccountNotices = lock.withLock { read().toDomain(now()) }

    override suspend fun savePendingEmailChange(change: PendingEmailChange) = update {
        it.copy(pendingUserId = change.userId, pendingEmail = change.newEmail, pendingAtMillis = now())
    }

    override suspend fun clearPendingEmailChange() = update { it.withoutPending() }

    override suspend fun markPasswordChanged() =
        update { it.copy(passwordChanged = true, passwordMaybeChanged = false) }

    override suspend fun markPasswordMaybeChanged() = update {
        if (it.passwordChanged) it else it.copy(passwordMaybeChanged = true)
    }

    override suspend fun clearPasswordChanged() =
        update { it.copy(passwordChanged = false, passwordMaybeChanged = false) }

    override suspend fun markAccountGone() = update { it.copy(accountGone = true) }

    override suspend fun clearAccountGone() = update { it.copy(accountGone = false) }

    override suspend fun clearForUser(userId: String) = update {
        val cleaned = if (it.pendingUserId == userId) it.withoutPending() else it
        cleaned.copy(passwordChanged = false, passwordMaybeChanged = false)
    }

    override suspend fun markDeletionInFlight(userId: String) =
        update { it.withDeletion(userId, DeletionStage.InFlight, null) }

    override suspend fun markDeletionUncertain(userId: String) =
        update { it.withDeletion(userId, DeletionStage.Uncertain, now()) }

    override suspend fun markDeletionConfirmed(userId: String) =
        update { it.withDeletion(userId, DeletionStage.Confirmed, null) }

    override suspend fun clearDeletion() = update { it.withoutDeletion() }

    override suspend fun confirmAlive(userId: String, startedAtMillis: Long) = update {
        val endedAt = it.deletionEndedAtMillis
        val proves = it.deletionUserId == userId && it.deletionStage == DeletionStage.Uncertain.name &&
            endedAt != null && startedAtMillis >= endedAt
        if (proves) it.withoutDeletion() else it
    }

    override suspend fun settleInFlightDeletion() = update {
        val userId = it.deletionUserId
        if (userId != null && it.deletionStage == DeletionStage.InFlight.name) {
            it.withDeletion(userId, DeletionStage.Uncertain, now())
        } else {
            it
        }
    }

    private suspend fun update(change: (Stored) -> Stored) = lock.withLock {
        val current = read()
        val next = change(current)
        if (next == current) return@withLock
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
        val pendingAtMillis: Long? = null,
        val passwordChanged: Boolean = false,
        val passwordMaybeChanged: Boolean = false,
        val accountGone: Boolean = false,
        val deletionUserId: String? = null,
        val deletionStage: String? = null,
        val deletionEndedAtMillis: Long? = null,
    ) {
        fun withoutPending() = copy(pendingUserId = null, pendingEmail = null, pendingAtMillis = null)

        fun withoutDeletion() = copy(deletionUserId = null, deletionStage = null, deletionEndedAtMillis = null)

        fun withDeletion(userId: String, stage: DeletionStage, endedAtMillis: Long?) =
            copy(deletionUserId = userId, deletionStage = stage.name, deletionEndedAtMillis = endedAtMillis)

        fun toDomain(nowMillis: Long): AccountNotices {
            val pendingValid = pendingAtMillis != null && nowMillis - pendingAtMillis < PENDING_VALIDITY_MILLIS
            val stage = DeletionStage.entries.firstOrNull { it.name == deletionStage }
            return AccountNotices(
                pendingEmailChange = if (pendingUserId != null && pendingEmail != null && pendingValid) {
                    PendingEmailChange(pendingUserId, pendingEmail)
                } else {
                    null
                },
                passwordChanged = passwordChanged,
                passwordMaybeChanged = passwordMaybeChanged,
                accountGone = accountGone,
                deletion = if (deletionUserId != null && stage != null) {
                    DeletionRequest(deletionUserId, stage)
                } else {
                    null
                },
            )
        }

        override fun toString() = "Stored"
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
        val logger = Logger.withTag("AccountNotices")
        val PENDING_VALIDITY_MILLIS = 3.days.inWholeMilliseconds
    }
}
