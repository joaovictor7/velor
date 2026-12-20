package app.velor.core.testing.finance

import app.velor.core.domain.finance.exchange.StorageOwner
import app.velor.core.domain.finance.sync.PreferenceState
import app.velor.core.domain.finance.sync.PrincipalCurrencySync
import app.velor.core.domain.finance.sync.ServerPreference
import app.velor.core.domain.finance.sync.acceptsServer
import kotlin.time.Instant

/** In-memory [PrincipalCurrencySync]; [choose] is what the Settings screen does through the repository. */
class FakePrincipalCurrencySync(var userId: String = "user-1") : PrincipalCurrencySync {
    var state: PreferenceState? = null

    fun choose(currency: String, at: Instant) {
        val previous = state
        state = PreferenceState(currency, at, previous?.version ?: 0, (previous?.pendingChange ?: 0) + 1)
    }

    override suspend fun readPending() = state?.takeIf { it.isPending }

    override suspend fun confirmSent(owner: StorageOwner, sent: PreferenceState, version: Long?): Boolean? {
        if (StorageOwner(userId) != owner) return null
        val current = state ?: return false
        val unchanged = current.pendingChange == sent.pendingChange
        state = PreferenceState(
            current.currency,
            current.updatedAt,
            maxOf(current.version, version ?: 0),
            if (unchanged) 0 else current.pendingChange,
        )
        return unchanged
    }

    override suspend fun applyFromServer(owner: StorageOwner, server: ServerPreference): Boolean? {
        if (StorageOwner(userId) != owner) return null
        val accepted = state.acceptsServer(server)
        if (accepted) state = PreferenceState(server.principalCurrency, server.updatedAt, server.version, 0)
        return accepted
    }
}
