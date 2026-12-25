package app.velor.core.domain.repository

import app.velor.core.domain.model.auth.AccountNotices
import app.velor.core.domain.model.auth.PendingEmailChange

/**
 * What the sign-in screen explains after the session ended on its own, and the marker of an account deletion that
 * has not been settled, kept protected like the session. A failure to read or write is never thrown: reading returns
 * empty notices and writing does nothing. A pending e-mail change older than its validity is not returned.
 */
interface AccountNoticeRepository {
    suspend fun get(): AccountNotices

    suspend fun savePendingEmailChange(change: PendingEmailChange)

    suspend fun clearPendingEmailChange()

    suspend fun markPasswordChanged()

    /** The password may have changed but the server never confirmed it; shown only after the session ended. */
    suspend fun markPasswordMaybeChanged()

    suspend fun clearPasswordChanged()

    /** The server said the account no longer exists and the session was ended; shown by the sign-in screen. */
    suspend fun markAccountGone()

    suspend fun clearAccountGone()

    /**
     * Removes what is kept for [userId] (pending e-mail change and password notices), never the deletion marker nor
     * the account-gone notice.
     */
    suspend fun clearForUser(userId: String)

    /**
     * Written before the deletion request is sent: a refused session does not erase data while it is in flight.
     * Markers are kept per user and a confirmed one is never demoted by this or [markDeletionUncertain].
     */
    suspend fun markDeletionInFlight(userId: String)

    /** The attempt ended without a certain answer; a later refusal of the session erases the data of [userId]. */
    suspend fun markDeletionUncertain(userId: String)

    /** The server confirmed the deletion; the local cleanup must be repeated until [completeDeletion]. */
    suspend fun markDeletionConfirmed(userId: String)

    /** Removes the marker of [userId] after a certain refusal; a confirmed marker is never removed by it. */
    suspend fun clearDeletion(userId: String)

    /** Removes the marker of [userId] whatever its stage; only the cleanup that removed everything calls it. */
    suspend fun completeDeletion(userId: String)

    /** Proof that the account of [userId] exists: clears an uncertain marker if the call began after it ended. */
    suspend fun confirmAlive(userId: String, startedAtMillis: Long)

    /** Turns a marker left in flight by a process that died into an uncertain one. */
    suspend fun settleInFlightDeletion()

    /** Keeps how many unsent changes were lost with a refused session; zero removes the notice. */
    suspend fun saveUnsentChanges(count: Int) = Unit
}
