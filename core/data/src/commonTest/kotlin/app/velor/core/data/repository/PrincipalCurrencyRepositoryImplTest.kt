package app.velor.core.data.repository

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import app.cash.turbine.test
import app.velor.core.data.datasource.PreferenceDataSource
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.AuthUser
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.testing.BaseTest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PrincipalCurrencyRepositoryImplTest : BaseTest() {

    private class InMemoryPreferenceDataSource : PreferenceDataSource {
        val state = MutableStateFlow<Preferences>(preferencesOf())

        override suspend fun <T> setData(key: Preferences.Key<T>, value: T) {
            state.update { current -> current.toMutablePreferences().also { it[key] = value } }
        }

        override fun <T> getData(onGetValue: (Preferences) -> T) = state.map(onGetValue)
    }

    private class FakeAuth(initial: AuthState) : AuthRepository {
        override val authState = MutableStateFlow(initial)

        override suspend fun signIn(email: String, password: String) = error("unused")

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
        val key = stringPreferencesKey(preferences.state.value.asMap().keys.single().name)
        preferences.setData(key, "XXX")

        assertEquals("BRL", repository.get())
    }

    @Test
    fun `GIVEN the stored key WHEN reading its name THEN it does not expose the user id`() = runTest {
        repository.set("USD")

        val name = preferences.state.value.asMap().keys.single().name
        assertEquals(false, name.contains("user-1"))
        assertEquals(true, name.startsWith("principal_currency_"))
        assertEquals(stringPreferencesKey(name), preferences.state.value.asMap().keys.single())
    }
}
