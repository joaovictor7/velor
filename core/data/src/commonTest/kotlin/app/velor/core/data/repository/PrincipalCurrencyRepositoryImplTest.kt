package app.velor.core.data.repository

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import app.cash.turbine.test
import app.velor.core.data.datasource.PreferenceDataSource
import app.velor.core.domain.finance.exchange.StorageOwner
import app.velor.core.domain.finance.sync.ServerPreference
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.AuthUser
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.testing.BaseTest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okio.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class PrincipalCurrencyRepositoryImplTest : BaseTest() {

    private class InMemoryPreferenceDataSource : PreferenceDataSource {
        val state = MutableStateFlow<Preferences>(preferencesOf())
        var readFailures = 0
        var failWrites = false
        var reads = 0
            private set

        override suspend fun <T> setData(key: Preferences.Key<T>, value: T) {
            if (failWrites) throw IOException("write failed")
            state.update { current -> current.toMutablePreferences().also { it[key] = value } }
        }

        override suspend fun <T> update(block: (MutablePreferences) -> T): T {
            if (failWrites) throw IOException("write failed")
            val edited = state.value.toMutablePreferences()
            val result = block(edited)
            state.value = edited
            return result
        }

        override suspend fun <T> removeData(key: Preferences.Key<T>) {
            state.update { current -> current.toMutablePreferences().also { it.remove(key) } }
        }

        override fun <T> getData(onGetValue: (Preferences) -> T): Flow<T> = flow {
            reads++
            if (readFailures > 0) {
                readFailures--
                throw IOException("read failed")
            }
            emitAll(state.map(onGetValue))
        }
    }

    private class FakeAuth(initial: AuthState) : AuthRepository {
        override val authState = MutableStateFlow(initial)

        override suspend fun signIn(email: String, password: String) = error("unused")
        override suspend fun signInWithGoogle(idToken: String, nonce: String) = Unit

        override suspend fun signUp(displayName: String, email: String, password: String) = error("unused")

        override suspend fun resendVerification() = error("unused")

        override suspend fun refreshEmailVerified(): Boolean = error("unused")

        override suspend fun sendPasswordReset(email: String) = error("unused")

        override suspend fun signOut() = error("unused")

        override suspend fun invalidateSession() = error("unused")
    }

    private fun signedIn(userId: String) = AuthState.SignedIn(AuthUser(userId, null, null, true, emptyList()))

    private val preferences = InMemoryPreferenceDataSource()
    private val auth = FakeAuth(signedIn("user-1"))
    private val repository = PrincipalCurrencyRepositoryImpl(preferences, auth)

    @Test
    fun `GIVEN nothing stored WHEN observing THEN the default currency is emitted`() = runTest {
        repository.observe().test { assertEquals("BRL", awaitItem()) }
        assertEquals("BRL", repository.get())
    }

    @Test
    fun `GIVEN a chosen currency WHEN observing THEN it is emitted at once and on every change`() = runTest {
        repository.observe().test {
            assertEquals("BRL", awaitItem())
            repository.set("USD")
            assertEquals("USD", awaitItem())
            repository.set("EUR")
            assertEquals("EUR", awaitItem())
        }
        assertEquals("EUR", repository.get())
    }

    @Test
    fun `GIVEN two users WHEN one changes the currency THEN the other keeps its own`() = runTest {
        repository.set("USD")

        repository.observe().test {
            assertEquals("USD", awaitItem())
            auth.authState.value = signedIn("user-2")
            assertEquals("BRL", awaitItem())
            repository.set("GBP")
            assertEquals("GBP", awaitItem())
            auth.authState.value = signedIn("user-1")
            assertEquals("USD", awaitItem())
        }
    }

    @Test
    fun `GIVEN two users with a chosen currency WHEN clearing one THEN only that one goes back to the default`() =
        runTest {
            repository.set("USD")
            auth.authState.value = signedIn("user-2")
            repository.set("GBP")

            repository.clearOf("user-1")

            assertEquals("GBP", repository.get())
            auth.authState.value = signedIn("user-1")
            assertEquals("BRL", repository.get())
            auth.authState.value = signedIn("user-2")
            assertEquals("GBP", repository.get())
        }

    @Test
    fun `GIVEN the signed-in user with a chosen currency WHEN clearing it THEN the default is emitted and nothing stays stored`() =
        runTest {
            repository.set("USD")

            repository.observe().test {
                assertEquals("USD", awaitItem())
                repository.clearOf("user-1")
                assertEquals("BRL", awaitItem())
            }
            assertTrue(preferences.state.value.asMap().isEmpty())
        }

    @Test
    fun `GIVEN no signed-in user WHEN observing THEN the default is emitted and choosing is refused`() = runTest {
        auth.authState.value = AuthState.SignedOut

        assertEquals("BRL", repository.get())
        assertFailsWith<IllegalStateException> { repository.set("USD") }
    }

    @Test
    fun `GIVEN an unsupported code WHEN choosing it THEN it is refused and nothing is stored`() = runTest {
        assertFailsWith<IllegalArgumentException> { repository.set("JPY") }

        assertEquals("BRL", repository.get())
    }

    @Test
    fun `GIVEN a stored code that is not supported WHEN observing THEN the default is used`() = runTest {
        repository.set("USD")
        val key = stringPreferencesKey(
            preferences.state.value.asMap().keys.single { !it.name.contains("meta") }.name,
        )
        preferences.setData(key, "XXX")

        assertEquals("BRL", repository.get())
    }

    @Test
    fun `GIVEN the stored key WHEN reading its name THEN it does not expose the user id`() = runTest {
        repository.set("USD")

        val keys = preferences.state.value.asMap().keys
        assertEquals(2, keys.size)
        keys.forEach { key ->
            assertEquals(false, key.name.contains("user-1"))
            assertEquals(true, key.name.startsWith("principal_currency_"))
            assertEquals(stringPreferencesKey(key.name), key)
        }
    }

    @Test
    fun `GIVEN a read that fails once WHEN observing THEN the default is emitted and the stored currency follows`() =
        runTest {
            repository.set("USD")
            preferences.readFailures = 1

            repository.observe().test {
                assertEquals("BRL", awaitItem())
                assertEquals("USD", awaitItem())
                repository.set("EUR")
                assertEquals("EUR", awaitItem())
            }
        }

    @Test
    fun `GIVEN a read that always fails WHEN observing THEN the default is emitted once and retries are spaced`() =
        runTest {
            preferences.readFailures = Int.MAX_VALUE

            repository.observe().test {
                assertEquals("BRL", awaitItem())
                testScheduler.runCurrent()
                assertEquals(1, preferences.reads)
                testScheduler.advanceTimeBy(10_000)
                testScheduler.runCurrent()
                assertTrue(preferences.reads in 2..6)
                expectNoEvents()
            }

            val readsAfterCancel = preferences.reads
            testScheduler.advanceTimeBy(120_000)
            testScheduler.runCurrent()
            assertEquals(readsAfterCancel, preferences.reads)
        }

    @Test
    fun `GIVEN a read that keeps failing WHEN another user signs in THEN that user's currency still arrives`() =
        runTest {
            auth.authState.value = signedIn("user-2")
            repository.set("USD")
            auth.authState.value = signedIn("user-1")
            preferences.readFailures = Int.MAX_VALUE

            repository.observe().test {
                assertEquals("BRL", awaitItem())
                preferences.readFailures = 0
                auth.authState.value = signedIn("user-2")
                assertEquals("USD", awaitItem())
            }
        }

    @Test
    fun `GIVEN a read that fails WHEN getting THEN the default is returned`() = runTest {
        preferences.readFailures = Int.MAX_VALUE

        assertEquals("BRL", repository.get())
    }

    @Test
    fun `GIVEN a write that fails WHEN choosing THEN the error reaches the caller and nothing changes`() = runTest {
        preferences.failWrites = true

        repository.observe().test {
            assertEquals("BRL", awaitItem())
            assertFailsWith<IOException> { repository.set("USD") }
            expectNoEvents()
        }
        preferences.failWrites = false
        assertEquals("BRL", repository.get())
        repository.set("USD")
        assertEquals("USD", repository.get())
    }

    @Test
    fun `GIVEN a chosen currency WHEN reading the pending choice THEN it is pending until confirmed`() = runTest {
        assertEquals(null, repository.readPending())
        repository.set("USD")
        val pending = repository.readPending()
        assertEquals("USD", pending?.currency)
        assertEquals(1L, pending?.pendingChange)

        assertEquals(true, repository.confirmSent(StorageOwner("user-1"), checkNotNull(pending), 12))
        assertEquals(null, repository.readPending())
    }

    @Test
    fun `GIVEN a choice changed after it was read WHEN confirming THEN it stays pending with the version kept`() =
        runTest {
            repository.set("USD")
            val read = checkNotNull(repository.readPending())
            repository.set("EUR")

            assertEquals(false, repository.confirmSent(StorageOwner("user-1"), read, 12))

            val pending = checkNotNull(repository.readPending())
            assertEquals("EUR", pending.currency)
            assertEquals(12L, pending.version)
        }

    @Test
    fun `GIVEN a pending choice WHEN the server value arrives THEN the local choice stays`() = runTest {
        repository.set("USD")

        val incoming = ServerPreference("EUR", Instant.fromEpochMilliseconds(5), 9)
        val applied = repository.applyFromServer(StorageOwner("user-1"), incoming)

        assertEquals(false, applied)
        assertEquals("USD", repository.get())
    }

    @Test
    fun `GIVEN a confirmed choice WHEN a newer server value arrives THEN it replaces it`() = runTest {
        repository.set("USD")
        repository.confirmSent(StorageOwner("user-1"), checkNotNull(repository.readPending()), 3)

        val server = ServerPreference("EUR", Instant.fromEpochMilliseconds(5), 9)
        assertEquals(true, repository.applyFromServer(StorageOwner("user-1"), server))

        assertEquals("EUR", repository.get())
        assertEquals(null, repository.readPending())
    }

    @Test
    fun `GIVEN another owner WHEN writing the synchronization THEN nothing is written`() = runTest {
        repository.set("USD")
        val read = checkNotNull(repository.readPending())
        val other = StorageOwner("user-2")

        assertEquals(null, repository.confirmSent(other, read, 3))
        val incoming = ServerPreference("EUR", Instant.fromEpochMilliseconds(5), 9)
        assertEquals(null, repository.applyFromServer(other, incoming))
        assertEquals("USD", repository.get())
        assertEquals(1L, repository.readPending()?.pendingChange)
    }
}
