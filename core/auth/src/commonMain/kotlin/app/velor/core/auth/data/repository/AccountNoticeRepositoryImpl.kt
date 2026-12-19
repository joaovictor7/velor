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

    override suspend fun clearDeletion(userId: String) = update {
        if (it.deletions[userId]?.stage == DeletionStage.Confirmed.name) it else it.withoutDeletion(userId)
    }

    override suspend fun completeDeletion(userId: String) = update { it.withoutDeletion(userId) }

    override suspend fun confirmAlive(userId: String, startedAtMillis: Long) = update {
        val deletion = it.deletions[userId]
        val endedAt = deletion?.endedAtMillis
        val proves = deletion?.stage == DeletionStage.Uncertain.name && endedAt != null && startedAtMillis >= endedAt
        if (proves) it.withoutDeletion(userId) else it
    }

    override suspend fun settleInFlightDeletion() = update {
        val settledAt = now()
        it.copy(
            deletions = it.deletions.mapValues { (_, deletion) ->
                if (deletion.stage == DeletionStage.InFlight.name) {
                    StoredDeletion(DeletionStage.Uncertain.name, settledAt)
                } else {
                    deletion
                }
            },
        )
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
        store.get()?.let { json.decodeFromString(Stored.serializer(), it).withLegacyDeletion() } ?: Stored()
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
        val deletions: Map<String, StoredDeletion> = emptyMap(),
        val deletionUserId: String? = null,
        val deletionStage: String? = null,
        val deletionEndedAtMillis: Long? = null,
    ) {
        fun withoutPending() = copy(pendingUserId = null, pendingEmail = null, pendingAtMillis = null)

        fun withoutDeletion(userId: String) = copy(deletions = deletions - userId)

        fun withDeletion(userId: String, stage: DeletionStage, endedAtMillis: Long?): Stored {
            val confirmed = deletions[userId]?.stage == DeletionStage.Confirmed.name
            if (confirmed && stage != DeletionStage.Confirmed) return this
            return copy(deletions = deletions + (userId to StoredDeletion(stage.name, endedAtMillis)))
        }

        fun withLegacyDeletion(): Stored {
            if (deletionUserId == null) return this
            val legacy = StoredDeletion(deletionStage.orEmpty(), deletionEndedAtMillis)
            return copy(
                deletions = if (deletionStage == null) deletions else mapOf(deletionUserId to legacy) + deletions,
                deletionUserId = null,
                deletionStage = null,
                deletionEndedAtMillis = null,
            )
        }

        fun toDomain(nowMillis: Long): AccountNotices {
            val pendingValid = pendingAtMillis != null && nowMillis - pendingAtMillis < PENDING_VALIDITY_MILLIS
            return AccountNotices(
                pendingEmailChange = if (pendingUserId != null && pendingEmail != null && pendingValid) {
                    PendingEmailChange(pendingUserId, pendingEmail)
                } else {
                    null
                },
                passwordChanged = passwordChanged,
                passwordMaybeChanged = passwordMaybeChanged,
                accountGone = accountGone,
                deletions = deletions.mapNotNull { (userId, deletion) ->
                    DeletionStage.entries.firstOrNull { it.name == deletion.stage }?.let { DeletionRequest(userId, it) }
                },
            )
        }

        override fun toString() = "Stored"
    }

    @Serializable
    private data class StoredDeletion(val stage: String, val endedAtMillis: Long? = null)

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
        val logger = Logger.withTag("AccountNotices")
        val PENDING_VALIDITY_MILLIS = 3.days.inWholeMilliseconds
    }
}
