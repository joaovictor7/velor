package app.velor.core.data.repository

import androidx.datastore.preferences.core.stringPreferencesKey
import app.velor.core.data.datasource.PreferenceDataSource
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.SupportedCurrencies
import app.velor.core.domain.finance.exchange.StorageOwner
import app.velor.core.domain.finance.repository.PrincipalCurrencyRepository
import app.velor.core.domain.finance.sync.PreferenceState
import app.velor.core.domain.finance.sync.PrincipalCurrencySync
import app.velor.core.domain.finance.sync.ServerPreference
import app.velor.core.domain.finance.sync.acceptsServer
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.repository.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import okio.Buffer
import kotlin.time.Clock
import kotlin.time.Instant

internal class PrincipalCurrencyRepositoryImpl(
    private val preferenceDataSource: PreferenceDataSource,
    private val authRepository: AuthRepository,
) : PrincipalCurrencyRepository, PrincipalCurrencySync {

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
        val key = keyOf(userId)
        val metaKey = metaKeyOf(userId)
        val now = Clock.System.now()
        preferenceDataSource.update { preferences ->
            val previous = preferences[metaKey]?.let(::parseMeta)
            preferences[key] = currency
            preferences[metaKey] = Meta(now.toEpochMilliseconds(), previous?.version ?: 0, (previous?.pending ?: 0) + 1)
                .encode()
        }
    }

    override suspend fun clearOf(userId: String) {
        preferenceDataSource.update { preferences ->
            preferences.remove(keyOf(userId))
            preferences.remove(metaKeyOf(userId))
        }
    }

    override suspend fun readPending(): PreferenceState? {
        val userId = currentUserId() ?: return null
        val key = keyOf(userId)
        val metaKey = metaKeyOf(userId)
        return preferenceDataSource.getData { stateOf(it[key], it[metaKey]) }.first()?.takeIf { it.isPending }
    }

    override suspend fun confirmSent(owner: StorageOwner, sent: PreferenceState, version: Long?): Boolean? {
        val userId = currentUserId()?.takeIf { StorageOwner(it) == owner } ?: return null
        val key = keyOf(userId)
        val metaKey = metaKeyOf(userId)
        return preferenceDataSource.update { preferences ->
            val state = stateOf(preferences[key], preferences[metaKey]) ?: return@update false
            val unchanged = state.pendingChange == sent.pendingChange
            preferences[metaKey] = Meta(
                state.updatedAt.toEpochMilliseconds(),
                maxOf(state.version, version ?: 0),
                if (unchanged) 0 else state.pendingChange,
            ).encode()
            unchanged
        }
    }

    override suspend fun applyFromServer(owner: StorageOwner, server: ServerPreference): Boolean? {
        val userId = currentUserId()?.takeIf { StorageOwner(it) == owner } ?: return null
        val key = keyOf(userId)
        val metaKey = metaKeyOf(userId)
        return preferenceDataSource.update { preferences ->
            val accepted = stateOf(preferences[key], preferences[metaKey]).acceptsServer(server)
            if (accepted) {
                preferences[key] = server.principalCurrency
                preferences[metaKey] = Meta(server.updatedAt.toEpochMilliseconds(), server.version, 0).encode()
            }
            accepted
        }
    }

    private fun currentUserId() = userIdOf(authRepository.authState.value)

    private fun stateOf(currency: String?, meta: String?): PreferenceState? {
        if (currency == null) return null
        val parsed = meta?.let(::parseMeta) ?: Meta(updatedAtMillis = 0, version = 0, pending = 1)
        return PreferenceState(
            currency = currency,
            updatedAt = Instant.fromEpochMilliseconds(parsed.updatedAtMillis),
            version = parsed.version,
            pendingChange = parsed.pending,
        )
    }

    private class Meta(val updatedAtMillis: Long, val version: Long, val pending: Long) {
        fun encode() = "$updatedAtMillis$META_SEPARATOR$version$META_SEPARATOR$pending"
    }

    private fun parseMeta(value: String): Meta? {
        val parts = value.split(META_SEPARATOR)
        if (parts.size != META_PARTS) return null
        val numbers = parts.map { it.toLongOrNull() ?: return null }
        return Meta(numbers[0], numbers[1], numbers[2])
    }

    private fun metaKeyOf(userId: String) =
        stringPreferencesKey("principal_currency_meta_" + Buffer().writeUtf8(userId).sha256().hex().take(HASH_LENGTH))

    private fun userIdOf(state: AuthState): String? = (state as? AuthState.SignedIn)?.user?.userId

    private fun keyOf(userId: String) =
        stringPreferencesKey("principal_currency_" + Buffer().writeUtf8(userId).sha256().hex().take(HASH_LENGTH))

    private companion object {
        const val DEFAULT = FinanceLimits.DEFAULT_CURRENCY
        const val HASH_LENGTH = 32
        const val META_SEPARATOR = "|"
        const val META_PARTS = 3
        const val RETRY_BASE_MS = 1_000L
        const val MAX_BACKOFF_SHIFT = 5L
    }
}
