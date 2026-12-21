package app.velor.core.domain.finance.sync

import app.velor.core.domain.finance.exchange.StorageOwner
import kotlin.time.Instant

/**
 * The principal currency with what synchronization needs: [updatedAt] of the last local choice, the [version] the
 * server gave and [pendingChange] (0 when it matches the server).
 */
class PreferenceState(val currency: String, val updatedAt: Instant, val version: Long, val pendingChange: Long) {
    val isPending get() = pendingChange > 0

    override fun toString() = "PreferenceState(version=$version, pending=$isPending)"
}

/**
 * The synchronization side of the principal currency of the signed-in user. Writes return null, writing nothing, when
 * the signed-in user is no longer the [owner].
 */
interface PrincipalCurrencySync {

    /** The choice not yet sent, or null. */
    suspend fun readPending(): PreferenceState?

    /** Records [version] (when not null) and clears the mark only if the choice did not change since it was read. */
    suspend fun confirmSent(owner: StorageOwner, sent: PreferenceState, version: Long?): Boolean?

    /** Stores [server] when [acceptsServer] says so; returns whether it did. */
    suspend fun applyFromServer(owner: StorageOwner, server: ServerPreference): Boolean?
}

/** A choice not yet sent always stays (it wins on arrival); otherwise the server value wins unless it is older. */
fun PreferenceState?.acceptsServer(server: ServerPreference): Boolean =
    this == null || (!isPending && server.version >= version)
