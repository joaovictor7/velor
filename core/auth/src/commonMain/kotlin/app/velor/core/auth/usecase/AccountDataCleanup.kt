package app.velor.core.auth.usecase

import app.velor.core.domain.model.auth.DeletionStage
import app.velor.core.domain.repository.AccountNoticeRepository
import app.velor.core.domain.repository.UserDataEraser
import co.touchlab.kermit.Logger
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/**
 * The single place that removes what this device keeps for an account that no longer exists. Every signal that the
 * account is gone (the server confirmed the deletion, or refused the session while a deletion was left uncertain)
 * must end in [eraseAll].
 */
class AccountDataCleanup(
    private val eraser: UserDataEraser,
    private val notices: AccountNoticeRepository,
) {

    /**
     * Erases the data of [userId] and clears the deletion marker only when everything was removed. Until then the
     * marker stays confirmed and [resumePending] repeats the cleanup. Returns whether everything was removed.
     */
    suspend fun eraseAll(userId: String): Boolean = withContext(NonCancellable) {
        notices.markDeletionConfirmed(userId)
        val erased = attempt { eraser.erase(userId) }
        val cleaned = attempt { notices.clearForUser(userId) }
        val complete = erased && cleaned
        if (complete) notices.completeDeletion(userId)
        complete
    }

    /**
     * Called when the server refused the session of [userId]; erases only when a deletion was left pending.
     * [unsentChanges] is how many changes are lost with the session, kept to be told at the next sign-in.
     */
    suspend fun onSessionRefused(userId: String, unsentChanges: Int = 0) {
        if (unsentChanges > 0) notices.saveUnsentChanges(unsentChanges)
        val request = notices.get().deletionOf(userId) ?: return
        if (request.userId == userId && request.stage != DeletionStage.InFlight) eraseAll(userId)
    }

    /** Repeats every confirmed deletion left half done and returns their users; call before the session is restored. */
    suspend fun resumePending(): List<String> {
        notices.settleInFlightDeletion()
        val confirmed = notices.get().deletions.filter { it.stage == DeletionStage.Confirmed }.map { it.userId }
        confirmed.forEach { eraseAll(it) }
        return confirmed
    }

    private suspend fun attempt(step: suspend () -> Unit): Boolean = try {
        step()
        true
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Logger.withTag("AccountCleanup").e { "Local cleanup failed: ${error::class.simpleName}" }
        false
    }
}
