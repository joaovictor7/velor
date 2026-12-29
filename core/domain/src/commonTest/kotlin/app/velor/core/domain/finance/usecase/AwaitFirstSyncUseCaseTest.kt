package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.exchange.StorageOwner
import app.velor.core.domain.finance.repository.SyncLocalStore
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.sync.SyncState
import app.velor.core.domain.finance.transaction
import app.velor.core.domain.model.auth.AuthProvider
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.AuthUser
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeLedgerReadingRepository
import app.velor.core.testing.finance.FakeSyncLocalStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class AwaitFirstSyncUseCaseTest {

    private class FakeAuth(initial: AuthState) : AuthRepository {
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

    private val owner = StorageOwner("user-1")
    private val at = Instant.fromEpochMilliseconds(1_000)
    private val accounts = FakeFinancialAccountRepository()
    private val transactions = FakeFinancialTransactionRepository()
    private val store = FakeSyncLocalStore()
    private val auth = FakeAuth(signedIn(verified = true))
    private val online = MutableStateFlow(true)
    private val finished = MutableStateFlow<Long?>(null)
    private val generation = MutableStateFlow(1L)

    private fun signedIn(verified: Boolean) =
        AuthState.SignedIn(AuthUser("user-1", null, null, verified, listOf(AuthProvider.PASSWORD)))

    private fun TestScope.useCase(state: SyncLocalStore = store): ObserveLedgerUseCase {
        val await = AwaitFirstSyncUseCase(auth, state, finished, online)
        return ObserveLedgerUseCase(
            readings = FakeLedgerReadingRepository(accounts, transactions),
            clock = FakeFinanceClock(today = TODAY),
            dispatcher = StandardTestDispatcher(testScheduler),
            generation = generation,
            idleTimeout = 5.seconds,
            awaitFirstSync = { await(it) },
        )
    }

    private fun TestScope.collect(useCase: ObserveLedgerUseCase, into: MutableList<Ledger>): Job =
        backgroundScope.launch { useCase().collect { into += it } }

    private fun TestScope.deliveredAtOnce(useCase: ObserveLedgerUseCase = this.useCase()): List<Ledger> {
        val ledgers = mutableListOf<Ledger>()
        collect(useCase, ledgers)
        runCurrent()
        return ledgers
    }

    private fun givenRecords() = store.accounts.save(account(id = "stored"))

    @Test
    fun `GIVEN the first run is writing pages WHEN it succeeds THEN one ledger with everything is delivered`() =
        runTest {
            givenRecords()
            val ledgers = deliveredAtOnce()

            accounts.upsert(account(id = "a"))
            runCurrent()
            transactions.upsert(transaction(id = "t1"))
            runCurrent()
            transactions.upsert(transaction(id = "t2"))
            runCurrent()

            assertTrue(ledgers.isEmpty())

            store.recordSuccess(owner, at)
            runCurrent()

            assertEquals(2, ledgers.single().transactions.size)
            assertEquals(listOf("a"), ledgers.single().accounts.map { it.id })
        }

    @Test
    fun `GIVEN no run has started WHEN time passes THEN not even an empty ledger is delivered`() = runTest {
        val ledgers = deliveredAtOnce()

        advanceTimeBy(1.minutes)
        runCurrent()

        assertTrue(ledgers.isEmpty())
    }

    @Test
    fun `GIVEN a previous success WHEN collecting THEN the ledger is delivered without waiting`() = runTest {
        givenRecords()
        store.recordSuccess(owner, at)

        assertEquals(1, deliveredAtOnce().size)
    }

    @Test
    fun `GIVEN a failed run WHEN collecting THEN the ledger is delivered`() = runTest {
        givenRecords()
        val ledgers = deliveredAtOnce()

        store.recordFailure(owner, at, SyncNowUseCase.CODE_SERVER)
        runCurrent()

        assertEquals(1, ledgers.size)
    }

    @Test
    fun `GIVEN a previous success and no records WHEN collecting THEN it waits for the run to finish`() = runTest {
        store.recordSuccess(owner, at)
        val ledgers = deliveredAtOnce()

        advanceTimeBy(1.minutes)
        runCurrent()
        assertTrue(ledgers.isEmpty())

        finished.value = 1L
        runCurrent()
        assertEquals(1, ledgers.size)
    }

    @Test
    fun `GIVEN a failed run and no records WHEN collecting THEN it waits for the run to finish`() = runTest {
        val ledgers = deliveredAtOnce()

        store.recordFailure(owner, at, SyncNowUseCase.CODE_SERVER)
        runCurrent()
        assertTrue(ledgers.isEmpty())

        finished.value = 1L
        runCurrent()
        assertEquals(1, ledgers.size)
    }

    @Test
    fun `GIVEN a run that succeeds without records WHEN it succeeds THEN it waits for the run to finish`() = runTest {
        val ledgers = deliveredAtOnce()

        store.recordSuccess(owner, at)
        runCurrent()
        assertTrue(ledgers.isEmpty())

        finished.value = 1L
        runCurrent()
        assertEquals(1, ledgers.size)
    }

    @Test
    fun `GIVEN an e-mail not verified WHEN collecting THEN the ledger is delivered`() = runTest {
        auth.authState.value = signedIn(verified = false)

        assertEquals(1, deliveredAtOnce().size)
    }

    @Test
    fun `GIVEN no internet WHEN collecting THEN the ledger is delivered`() = runTest {
        online.value = false

        assertEquals(1, deliveredAtOnce().size)
    }

    @Test
    fun `GIVEN a run that ends without storing a state WHEN it ends THEN the ledger is delivered`() = runTest {
        val ledgers = deliveredAtOnce()

        finished.value = 1L
        runCurrent()

        assertEquals(1, ledgers.size)
    }

    @Test
    fun `GIVEN a sync state that cannot be read WHEN collecting THEN the ledger is delivered`() = runTest {
        val broken = object : SyncLocalStore by store {
            override fun observeState(): Flow<SyncState> = flow { error("unreadable") }
        }

        assertEquals(1, deliveredAtOnce(useCase(broken)).size)
    }

    @Test
    fun `GIVEN a delivered ledger after a failure WHEN a new attempt writes THEN nothing is held again`() = runTest {
        givenRecords()
        store.recordFailure(owner, at, SyncNowUseCase.CODE_NETWORK)
        val ledgers = deliveredAtOnce()

        transactions.upsert(transaction(id = "t1"))
        runCurrent()

        assertEquals(2, ledgers.size)
    }

    @Test
    fun `GIVEN a release without success WHEN the screen is left and reopened THEN it does not wait`() = runTest {
        finished.value = 1L
        val useCase = useCase()
        val first = mutableListOf<Ledger>()
        val job = collect(useCase, first)
        runCurrent()
        job.cancel()
        advanceTimeBy(6.seconds)
        runCurrent()

        assertEquals(1, deliveredAtOnce(useCase).size)
    }

    @Test
    fun `GIVEN another database WHEN its first run has not ended THEN it is held again`() = runTest {
        finished.value = 1L
        val ledgers = deliveredAtOnce()

        generation.value = 2L
        runCurrent()
        transactions.upsert(transaction(id = "t1"))
        runCurrent()

        assertEquals(1, ledgers.size)

        finished.value = 2L
        runCurrent()

        assertEquals(2, ledgers.size)
    }
}
