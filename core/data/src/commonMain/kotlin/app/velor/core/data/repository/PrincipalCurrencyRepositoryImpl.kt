package app.velor.core.data.repository

import androidx.datastore.preferences.core.stringPreferencesKey
import app.velor.core.data.datasource.PreferenceDataSource
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.SupportedCurrencies
import app.velor.core.domain.finance.repository.PrincipalCurrencyRepository
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.repository.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import okio.Buffer

internal class PrincipalCurrencyRepositoryImpl(
    private val preferenceDataSource: PreferenceDataSource,
    private val authRepository: AuthRepository,
) : PrincipalCurrencyRepository {

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observe(): Flow<String> = authRepository.authState
        .map(::userIdOf)
        .distinctUntilChanged()
        .flatMapLatest { userId ->
            if (userId == null) {
                flowOf(FinanceLimits.DEFAULT_CURRENCY)
            } else {
                val key = keyOf(userId)
                preferenceDataSource.getData { it[key]?.takeIf(SupportedCurrencies::isSupported) ?: DEFAULT }
                    .retryWhen { cause, attempt ->
                        if (cause is CancellationException) throw cause
                        emit(DEFAULT)
                        delay(RETRY_BASE_MS shl attempt.coerceAtMost(MAX_BACKOFF_SHIFT).toInt())
                        true
                    }
            }
        }
        .distinctUntilChanged()

    override suspend fun set(currency: String) {
        require(SupportedCurrencies.isSupported(currency)) { "Unsupported currency" }
        val userId = checkNotNull(userIdOf(authRepository.authState.value)) { "No signed-in user" }
        preferenceDataSource.setData(keyOf(userId), currency)
    }

    override suspend fun clearOf(userId: String) {
        preferenceDataSource.removeData(keyOf(userId))
    }

    private fun userIdOf(state: AuthState): String? = (state as? AuthState.SignedIn)?.user?.userId

    private fun keyOf(userId: String) =
        stringPreferencesKey("principal_currency_" + Buffer().writeUtf8(userId).sha256().hex().take(HASH_LENGTH))

    private companion object {
        const val DEFAULT = FinanceLimits.DEFAULT_CURRENCY
        const val HASH_LENGTH = 32
        const val RETRY_BASE_MS = 1_000L
        const val MAX_BACKOFF_SHIFT = 5L
    }
}
