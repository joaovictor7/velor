package app.velor.core.domain.repository

import app.velor.core.domain.model.auth.Account

interface AccountRepository {

    /**
     * Creates or updates the account on the server and returns it.
     * Throws an [app.velor.core.domain.model.auth.AuthError].
     */
    suspend fun syncAccount(): Account
}
