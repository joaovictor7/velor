package app.velor.core.testing.finance

import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.SupportedCurrencies
import app.velor.core.domain.finance.repository.PrincipalCurrencyRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakePrincipalCurrencyRepository(
    initial: String = FinanceLimits.DEFAULT_CURRENCY,
) : PrincipalCurrencyRepository {
    val current = MutableStateFlow(initial)

    override fun observe(): Flow<String> = current

    override suspend fun set(currency: String) {
        require(SupportedCurrencies.isSupported(currency))
        current.value = currency
    }

    override suspend fun clearOf(userId: String) {
        current.value = FinanceLimits.DEFAULT_CURRENCY
    }
}
