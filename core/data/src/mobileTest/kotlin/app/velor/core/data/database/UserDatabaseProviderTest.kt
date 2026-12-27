package app.velor.core.data.database

import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.finance.repository.FinanceStorageUnavailableException
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.AuthUser
import app.velor.core.domain.repository.AuthRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class UserDatabaseProviderTest {

    private class FakeDatabase(val userId: String) {
        val values = MutableStateFlow("data of $userId")
        var closed = false
    }

    private class FakeGateway : UserDatabaseGateway<FakeDatabase> {
        val events = mutableListOf<String>()
        var next: (String) -> UserDatabaseOpen<FakeDatabase> = { UserDatabaseOpen.Opened(FakeDatabase(it)) }
        var gate: CompletableDeferred<Unit>? = null
        val databases = mutableListOf<FakeDatabase>()

        override suspend fun open(userId: String): UserDatabaseOpen<FakeDatabase> {
            events += "open:$userId"
            gate?.await()
            return next(userId).also { result ->
                if (result is UserDatabaseOpen.Opened) databases += result.database
            }
        }

        override suspend fun delete(userId: String) {
            events += "delete:$userId"
        }

        override suspend fun preserveUnreadable(userId: String) {
            events += "preserve:$userId"
            next = { UserDatabaseOpen.Opened(FakeDatabase(it)) }
        }

        override fun close(database: FakeDatabase) {
            events += "close:${database.userId}"
            database.closed = true
        }
    }

    private class FakeAuth(initial: AuthState = AuthState.SignedOut) : AuthRepository {
        override val authState = MutableStateFlow(initial)

        override suspend fun signIn(email: String, password: String) = Unit
        override suspend fun signInWithGoogle(idToken: String, nonce: String) = Unit

        override suspend fun signUp(displayName: String, email: String, password: String) = Unit

        override suspend fun resendVerification() = Unit

        override suspend fun refreshEmailVerified() = true

        override suspend fun sendPasswordReset(email: String) = Unit

        override suspend fun signOut() = Unit

        override suspend fun invalidateSession() = Unit
    }

    private fun TestScope.dispatchers(): DispatcherProvider {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return object : DispatcherProvider {
            override val io: CoroutineDispatcher = dispatcher
            override val default: CoroutineDispatcher = dispatcher
        }
    }

    private fun signedIn(userId: String) = AuthState.SignedIn(AuthUser(userId, null, null, true, emptyList()))

    private class FakeReporter : UserDatabaseFailureReporter {
        val reports = mutableListOf<Pair<UserDatabaseFailure, Throwable>>()

        override suspend fun report(failure: UserDatabaseFailure, cause: Throwable) {
            reports += failure to cause
        }
    }

    private val reporter = FakeReporter()

    private fun TestScope.provider(auth: FakeAuth, gateway: FakeGateway) =
        UserDatabaseProvider(dispatchers(), auth, gateway, reporter)

    private fun UserDatabaseProvider<FakeDatabase>.readyUser() = (state.value as? UserDatabaseState.Ready)?.userId

    @Test
    fun `GIVEN a user switch WHEN the new user signs in THEN the previous file is closed before the next opens`() = runTest {
        val gateway = FakeGateway()
        val auth = FakeAuth(signedIn("A"))
        val provider = provider(auth, gateway)
        advanceUntilIdle()
        assertEquals("A", provider.readyUser())

        auth.authState.value = signedIn("B")
        advanceUntilIdle()

        assertEquals(listOf("open:A", "close:A", "open:B"), gateway.events)
        assertEquals("B", provider.readyUser())
        provider.close()
    }

    @Test
    fun `GIVEN a signed in user WHEN deleting that user THEN the database closes before its files are deleted`() = runTest {
        val gateway = FakeGateway()
        val provider = provider(FakeAuth(signedIn("A")), gateway)
        advanceUntilIdle()

        provider.deleteUser("A")

        assertEquals(listOf("open:A", "close:A", "delete:A"), gateway.events)
        assertEquals(FinanceStorageState.NoUser, provider.storageState.value)
        provider.close()
    }

    @Test
    fun `GIVEN a signed in user WHEN signing out THEN the database closes and nothing is preserved or deleted`() = runTest {
        val gateway = FakeGateway()
        val auth = FakeAuth(signedIn("A"))
        val provider = provider(auth, gateway)
        advanceUntilIdle()

        auth.authState.value = AuthState.SignedOut
        advanceUntilIdle()

        assertEquals(listOf("open:A", "close:A"), gateway.events)
        assertEquals(FinanceStorageState.NoUser, provider.storageState.value)
        provider.close()
    }

    @Test
    fun `GIVEN the same user WHEN the session emits again THEN the database is not reopened`() = runTest {
        val gateway = FakeGateway()
        val auth = FakeAuth(signedIn("A"))
        val provider = provider(auth, gateway)
        advanceUntilIdle()

        auth.authState.value = AuthState.SignedIn(AuthUser("A", "a@b.c", "Ana", false, emptyList()))
        advanceUntilIdle()

        assertEquals(listOf("open:A"), gateway.events)
        provider.close()
    }

    @Test
    fun `GIVEN a flow of user A WHEN the user changes THEN nothing from A is delivered afterwards`() = runTest {
        val gateway = FakeGateway()
        val auth = FakeAuth(signedIn("A"))
        val provider = provider(auth, gateway)
        val received = mutableListOf<String>()
        val job = launch { provider.observe { it.values }.collect { received += it } }
        advanceUntilIdle()
        val databaseA = gateway.databases.single()

        auth.authState.value = signedIn("B")
        advanceUntilIdle()
        databaseA.values.value = "late data of A"
        advanceUntilIdle()

        assertEquals(listOf("data of A", "data of B"), received)
        job.cancel()
        provider.close()
    }

    @Test
    fun `GIVEN a buffered value of user A WHEN the user changes THEN a slow collector never receives it`() = runTest {
        assertBufferedValueIsDropped(next = signedIn("B"), expected = listOf("data of A", "data of B"))
    }

    @Test
    fun `GIVEN a buffered value of user A WHEN signing out THEN a slow collector never receives it`() = runTest {
        assertBufferedValueIsDropped(next = AuthState.SignedOut, expected = listOf("data of A"))
    }

    private suspend fun TestScope.assertBufferedValueIsDropped(next: AuthState, expected: List<String>) {
        val gateway = FakeGateway()
        val auth = FakeAuth(signedIn("A"))
        val provider = provider(auth, gateway)
        val received = mutableListOf<String>()
        val busy = CompletableDeferred<Unit>()
        val job = launch {
            provider.observe { it.values }.collect {
                received += it
                busy.await()
            }
        }
        advanceUntilIdle()
        gateway.databases.single().values.value = "buffered data of A"
        advanceUntilIdle()

        auth.authState.value = next
        advanceUntilIdle()
        busy.complete(Unit)
        advanceUntilIdle()

        assertEquals(expected, received)
        job.cancel()
        provider.close()
    }

    @Test
    fun `GIVEN a slow open WHEN another user signs in THEN the first database is closed and the last is ready`() =
        runTest {
            val gateway = FakeGateway().apply { gate = CompletableDeferred() }
            val auth = FakeAuth(signedIn("A"))
            val provider = provider(auth, gateway)
            val states = mutableListOf<FinanceStorageState>()
            val watcher = launch { provider.storageState.collect { states += it } }
            advanceUntilIdle()

            auth.authState.value = signedIn("B")
            advanceUntilIdle()
            gateway.gate?.complete(Unit)
            advanceUntilIdle()

            assertEquals("B", provider.readyUser())
            assertTrue(gateway.databases.first { it.userId == "A" }.closed)
            assertFalse(gateway.databases.first { it.userId == "B" }.closed)
            assertFalse(FinanceStorageState.Failed in states)
            watcher.cancel()
            provider.close()
        }

    @Test
    fun `GIVEN a call in progress WHEN the user changes THEN the old database closes only after it ends`() = runTest {
        val gateway = FakeGateway()
        val auth = FakeAuth(signedIn("A"))
        val provider = provider(auth, gateway)
        advanceUntilIdle()
        val release = CompletableDeferred<Unit>()
        var result: Throwable? = null
        launch {
            result = runCatching { provider.use { release.await(); error("write on a database being closed") } }
                .exceptionOrNull()
        }
        advanceUntilIdle()

        auth.authState.value = signedIn("B")
        runCurrent()
        assertFalse(gateway.databases.first { it.userId == "A" }.closed)

        release.complete(Unit)
        advanceUntilIdle()

        assertTrue(gateway.databases.first { it.userId == "A" }.closed)
        assertIs<FinanceStorageUnavailableException>(result)
        assertEquals("B", provider.readyUser())
        provider.close()
    }

    @Test
    fun `GIVEN an unreadable file WHEN the session emits again THEN it is not touched until recovery`() = runTest {
        val gateway = FakeGateway().apply { next = { UserDatabaseOpen.Unreadable(IllegalStateException("bad")) } }
        val auth = FakeAuth(signedIn("A"))
        val provider = provider(auth, gateway)
        advanceUntilIdle()
        auth.authState.value = AuthState.SignedIn(AuthUser("A", "a@b.c", null, true, emptyList()))
        advanceUntilIdle()

        assertEquals(FinanceStorageState.Unreadable, provider.storageState.value)
        assertEquals(listOf("open:A"), gateway.events)

        var recovered = false
        launch { recovered = provider.recoverUnreadable() }
        advanceUntilIdle()

        assertTrue(recovered)
        assertEquals(listOf("open:A", "preserve:A", "open:A"), gateway.events)
        assertEquals("A", provider.readyUser())
        provider.close()
    }

    @Test
    fun `GIVEN failures WHEN opening THEN only the exception types are reported`() = runTest {
        val gateway = FakeGateway().apply {
            next = { UserDatabaseOpen.Failed(IllegalStateException("/data/user/0/app/secret-user.db", Exception("x"))) }
        }
        val provider = provider(FakeAuth(signedIn("A")), gateway)
        advanceUntilIdle()

        assertEquals(listOf(UserDatabaseFailure.FAILED), reporter.reports.map { it.first })
        provider.close()
    }

    @Test
    fun `GIVEN a ready database WHEN recovering THEN nothing is moved`() = runTest {
        val gateway = FakeGateway()
        val provider = provider(FakeAuth(signedIn("A")), gateway)
        advanceUntilIdle()

        var recovered = true
        launch { recovered = provider.recoverUnreadable() }
        advanceUntilIdle()

        assertFalse(recovered)
        assertEquals(listOf("open:A"), gateway.events)
        provider.close()
    }

    @Test
    fun `GIVEN a failed open WHEN retrying THEN the database opens and calls fail meanwhile`() = runTest {
        val gateway = FakeGateway().apply { next = { UserDatabaseOpen.Failed(IllegalStateException("keystore")) } }
        val provider = provider(FakeAuth(signedIn("A")), gateway)
        advanceUntilIdle()
        assertEquals(FinanceStorageState.Failed, provider.storageState.value)
        var failure: Throwable? = null
        launch { failure = runCatching { provider.use { it.userId } }.exceptionOrNull() }
        advanceUntilIdle()
        assertIs<FinanceStorageUnavailableException>(failure)

        gateway.next = { UserDatabaseOpen.Opened(FakeDatabase(it)) }
        launch { provider.retry() }
        advanceUntilIdle()

        assertEquals("A", provider.readyUser())
        provider.close()
    }

    @Test
    fun `GIVEN no signed in user WHEN a call needs the database THEN it fails as unavailable`() = runTest {
        val provider = provider(FakeAuth(AuthState.SignedOut), FakeGateway())
        advanceUntilIdle()

        val error = assertFailsWith<FinanceStorageUnavailableException> { provider.use { it.userId } }

        assertEquals(FinanceStorageState.NoUser, error.state)
        provider.close()
    }
}
