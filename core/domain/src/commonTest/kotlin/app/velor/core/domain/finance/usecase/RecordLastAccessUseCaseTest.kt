package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.transaction
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.AuthUser
import app.velor.core.domain.model.lastaccess.LastAccessSnapshot
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.repository.LastAccessSnapshotRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeLedgerReadingRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class RecordLastAccessUseCaseTest {

    private class FakeSnapshots(var stored: LastAccessSnapshot? = null) : LastAccessSnapshotRepository {
        var saves = 0
        var clears = 0

        override suspend fun getSnapshot() = stored

        override suspend fun save(snapshot: LastAccessSnapshot) {
            saves++
            stored = snapshot
        }

        override suspend fun clear() {
            clears++
            stored = null
        }
    }

    private class FakeAuth(initial: AuthState) : AuthRepository {
        override val authState: MutableStateFlow<AuthState> = MutableStateFlow(initial)

        override suspend fun signIn(email: String, password: String) = Unit
        override suspend fun signInWithGoogle(idToken: String, nonce: String) = Unit

        override suspend fun signUp(displayName: String, email: String, password: String) = Unit

        override suspend fun resendVerification() = Unit

        override suspend fun refreshEmailVerified() = true

        override suspend fun sendPasswordReset(email: String) = Unit

        override suspend fun signOut() = Unit

        override suspend fun invalidateSession() = Unit
    }

    private fun signedIn(id: String) = AuthState.SignedIn(AuthUser(id, null, null, true, emptyList()))

    private val accounts = FakeFinancialAccountRepository(listOf(account(id = "a")))
    private val transactions = FakeFinancialTransactionRepository()
    private val snapshots = FakeSnapshots()
    private val auth = FakeAuth(signedIn("u1"))

    private fun TestScope.useCase(): RecordLastAccessUseCase {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return RecordLastAccessUseCase(
            observeLedger = ObserveLedgerUseCase(
                FakeLedgerReadingRepository(accounts, transactions),
                FakeFinanceClock(today = TODAY),
                dispatcher,
            ),
            snapshots = snapshots,
            authRepository = auth,
            dispatcher = dispatcher,
            settleTime = 1.seconds,
            retryDelay = 10.seconds,
        )
    }

    @Test
    fun `GIVEN a signed in user WHEN the ledger changes THEN the summary is written once it settles`() = runTest {
        val job = backgroundScope.launch { useCase()() }
        runCurrent()
        advanceTimeBy(2.seconds)
        runCurrent()
        assertEquals("u1", snapshots.stored?.userId)
        val first = snapshots.saves

        transactions.upsert(transaction(id = "t1", settledOn = TODAY))
        transactions.upsert(transaction(id = "t2", settledOn = TODAY))
        runCurrent()
        assertEquals(first, snapshots.saves)
        advanceTimeBy(2.seconds)
        runCurrent()

        assertEquals(first + 1, snapshots.saves)
        assertEquals(2, snapshots.stored?.entries?.size)
        job.cancel()
    }

    @Test
    fun `GIVEN a halted user WHEN the ledger changes THEN nothing is saved for that user but other users still are`() = runTest {
        val recorder = useCase()
        val job = backgroundScope.launch { recorder() }
        runCurrent()
        advanceTimeBy(2.seconds)
        runCurrent()
        val saves = snapshots.saves

        recorder.halt("u1")
        transactions.upsert(transaction(id = "t1", settledOn = TODAY))
        advanceTimeBy(2.seconds)
        runCurrent()
        assertEquals(saves, snapshots.saves)
        auth.authState.value = signedIn("u2")
        runCurrent()
        advanceTimeBy(2.seconds)
        runCurrent()

        assertEquals("u2", snapshots.stored?.userId)
        job.cancel()
    }

    @Test
    fun `GIVEN the summary of another user WHEN a new user signs in with no entries THEN it is replaced`() = runTest {
        snapshots.stored = LastAccessSnapshot("u0", kotlinx.datetime.YearMonth(2026, 6), 15, emptyList(), emptyList())
        auth.authState.value = signedIn("u2")
        val job = backgroundScope.launch { useCase()() }
        runCurrent()
        advanceTimeBy(2.seconds)
        runCurrent()

        assertEquals("u2", snapshots.stored?.userId)
        job.cancel()
    }

    @Test
    fun `GIVEN the summary of another user WHEN a new user signs in THEN it is discarded without recording`() = runTest {
        snapshots.stored = LastAccessSnapshot("u0", kotlinx.datetime.YearMonth(2026, 6), 15, emptyList(), emptyList())
        auth.authState.value = signedIn("u2")
        val job = backgroundScope.launch { useCase().discardOfOtherUsers() }
        runCurrent()
        advanceTimeBy(5.seconds)
        runCurrent()

        assertEquals(1, snapshots.clears)
        assertNull(snapshots.stored)
        assertEquals(0, snapshots.saves)
        job.cancel()
    }

    @Test
    fun `GIVEN the summary of the same user WHEN the user signs in THEN it is kept`() = runTest {
        val kept = LastAccessSnapshot("u1", kotlinx.datetime.YearMonth(2026, 6), 15, emptyList(), emptyList())
        snapshots.stored = kept
        val job = backgroundScope.launch { useCase().discardOfOtherUsers() }
        runCurrent()

        assertEquals(0, snapshots.clears)
        assertEquals(kept, snapshots.stored)
        job.cancel()
    }

    @Test
    fun `GIVEN a user signed in WHEN another signs in later THEN the summary of the first is discarded`() = runTest {
        snapshots.stored = LastAccessSnapshot("u1", kotlinx.datetime.YearMonth(2026, 6), 15, emptyList(), emptyList())
        val job = backgroundScope.launch { useCase().discardOfOtherUsers() }
        runCurrent()
        auth.authState.value = AuthState.SignedOut
        runCurrent()
        assertEquals(0, snapshots.clears)

        auth.authState.value = signedIn("u2")
        runCurrent()

        assertEquals(1, snapshots.clears)
        assertNull(snapshots.stored)
        job.cancel()
    }

    @Test
    fun `GIVEN no user signed in WHEN running THEN nothing is written and the summary is kept`() = runTest {
        val kept = LastAccessSnapshot("u0", kotlinx.datetime.YearMonth(2026, 6), 15, emptyList(), emptyList())
        snapshots.stored = kept
        auth.authState.value = AuthState.SignedOut
        val job = backgroundScope.launch { useCase()() }
        runCurrent()
        advanceTimeBy(5.seconds)
        runCurrent()

        assertEquals(0, snapshots.saves)
        assertEquals(kept, snapshots.stored)
        job.cancel()
    }

    @Test
    fun `GIVEN the user signs out WHEN another signs in THEN the recorder follows the new user`() = runTest {
        val job = backgroundScope.launch { useCase()() }
        runCurrent()
        advanceTimeBy(2.seconds)
        runCurrent()
        auth.authState.value = AuthState.SignedOut
        runCurrent()
        assertEquals("u1", snapshots.stored?.userId)

        auth.authState.value = signedIn("u2")
        runCurrent()
        advanceTimeBy(2.seconds)
        runCurrent()

        assertEquals("u2", snapshots.stored?.userId)
        assertNull(snapshots.stored?.takeIf { it.userId == "u1" })
        job.cancel()
    }
}
