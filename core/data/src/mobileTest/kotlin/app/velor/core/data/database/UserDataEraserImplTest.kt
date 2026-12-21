package app.velor.core.data.database

import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.database.VelorDatabase
import app.velor.core.domain.finance.usecase.RecordLastAccessUseCase
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.lastaccess.LastAccessSnapshot
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.repository.LastAccessSnapshotRepository
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeLedgerReadingRepository
import app.velor.core.testing.finance.FakePrincipalCurrencyRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

@OptIn(ExperimentalCoroutinesApi::class)
class UserDataEraserImplTest : BaseTest() {

    private class Gateway : UserDatabaseGateway<VelorDatabase> {
        val deleted = mutableListOf<String>()

        override suspend fun open(userId: String): UserDatabaseOpen<VelorDatabase> =
            UserDatabaseOpen.Failed(IllegalStateException("never opened"))

        override suspend fun preserveUnreadable(userId: String) = Unit

        override suspend fun delete(userId: String) {
            deleted += userId
        }

        override fun close(database: VelorDatabase) = Unit
    }

    private class Snapshots(private val failure: Exception? = null) : LastAccessSnapshotRepository {
        val cleared = mutableListOf<String>()

        override suspend fun getSnapshot(): LastAccessSnapshot? = null

        override suspend fun save(snapshot: LastAccessSnapshot) = Unit

        override suspend fun clear() = Unit

        override suspend fun clearOf(userId: String) {
            failure?.let { throw it }
            cleared += userId
        }
    }

    private class Auth : AuthRepository {
        override val authState = MutableStateFlow<AuthState>(AuthState.SignedOut)

        override suspend fun signIn(email: String, password: String) = Unit
        override suspend fun signInWithGoogle(idToken: String, nonce: String) = Unit

        override suspend fun signUp(displayName: String, email: String, password: String) = Unit

        override suspend fun resendVerification() = Unit

        override suspend fun refreshEmailVerified() = true

        override suspend fun sendPasswordReset(email: String) = Unit

        override suspend fun signOut() = Unit

        override suspend fun invalidateSession() = Unit
    }

    private val gateway = Gateway()
    private val principal = FakePrincipalCurrencyRepository(initial = "USD")

    private fun TestScope.eraser(snapshots: Snapshots): UserDataEraserImpl {
        val dispatcher: CoroutineDispatcher = StandardTestDispatcher(testScheduler)
        val dispatchers = object : DispatcherProvider {
            override val io = dispatcher
            override val main = dispatcher
            override val default = dispatcher
        }
        val auth = Auth()
        val reporter = UserDatabaseFailureReporter { _, _ -> }
        val ledger = ObserveLedgerUseCase(
            FakeLedgerReadingRepository(FakeFinancialAccountRepository(), FakeFinancialTransactionRepository()),
            FakeFinanceClock(),
            dispatcher,
        )
        return UserDataEraserImpl(
            UserDatabaseProvider(dispatchers, auth, gateway, reporter),
            RecordLastAccessUseCase(ledger, snapshots, auth, dispatcher),
            snapshots,
            principal,
        )
    }

    @Test
    fun `GIVEN a user WHEN erasing THEN the snapshot and the principal currency and the database go`() = runTest {
        val snapshots = Snapshots()
        val eraser = eraser(snapshots)
        advanceUntilIdle()

        eraser.erase("user")

        assertEquals(listOf("user"), snapshots.cleared)
        assertEquals("BRL", principal.current.value)
        assertEquals(listOf("user"), gateway.deleted)
    }

    @Test
    fun `GIVEN a step that fails WHEN erasing THEN the other steps still run and the failure is thrown`() = runTest {
        val eraser = eraser(Snapshots(failure = IllegalStateException("disk")))
        advanceUntilIdle()

        assertFailsWith<IllegalStateException> { eraser.erase("user") }

        assertEquals("BRL", principal.current.value)
        assertEquals(listOf("user"), gateway.deleted)
    }
}
