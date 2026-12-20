package app.velor.core.domain.finance.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** The principal currency of the signed-in user: the one the totals add up. Never changes any stored record. */
interface PrincipalCurrencyRepository {

    /**
     * The currency chosen by the current user, [app.velor.core.domain.finance.model.FinanceLimits.DEFAULT_CURRENCY]
     * until one is chosen, without a user or when the stored code is not supported. Emits again when the user
     * changes or chooses another one.
     */
    fun observe(): Flow<String>

    suspend fun get(): String = observe().first()

    /**
     * Stores [currency] for the current user, who must be signed in; throws [IllegalArgumentException] for a code
     * that is not in [app.velor.core.domain.finance.model.SupportedCurrencies].
     */
    suspend fun set(currency: String)

    /** Forgets the currency chosen by [userId], whether or not that user is signed in. */
    suspend fun clearOf(userId: String)
}
