package app.velor.core.auth.usecase

import app.velor.core.domain.model.auth.Account
import app.velor.core.domain.model.auth.AccountNotices
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.auth.AuthProvider
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.AuthUser
import app.velor.core.domain.model.auth.PendingEmailChange
import app.velor.core.domain.repository.AccountNoticeRepository
import app.velor.core.domain.repository.AccountRepository
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.repository.UserDataEraser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DeleteUserAccountUseCaseTest {

    private val events = mutableListOf<String>()
    private val user = AuthUser("user-1", "ana@email.com", "Ana", true, listOf(AuthProvider.PASSWORD))

    private val auth = object : AuthRepository {
        override val authState = MutableStateFlow<AuthState>(AuthState.SignedIn(user))
        override suspend fun signIn(email: String, password: String) = Unit
        override suspend fun signInWithGoogle(idToken: String, nonce: String) = Unit
        override suspend fun signUp(displayName: String, email: String, password: String) = Unit
        override suspend fun resendVerification() = Unit
        override suspend fun refreshEmailVerified() = true
        override suspend fun sendPasswordReset(email: String) = Unit
        override suspend fun signOut() {
            events += "signOut"
        }

        override suspend fun invalidateSession() {
            events += "invalidate"
        }
    }

    private val eraser = object : UserDataEraser {
        var failWith: Exception? = null
        override suspend fun erase(userId: String) {
            events += "erase:$userId"
            failWith?.let { throw it }
        }
    }

    private val notices = object : AccountNoticeRepository {
        override suspend fun get() = AccountNotices()
        override suspend fun markAccountGone() = Unit
        override suspend fun clearAccountGone() = Unit
        override suspend fun savePendingEmailChange(change: PendingEmailChange) = Unit
        override suspend fun clearPendingEmailChange() = Unit
        override suspend fun markPasswordChanged() = Unit
        override suspend fun clearPasswordChanged() = Unit
        override suspend fun markPasswordMaybeChanged() = Unit
        override suspend fun clearForUser(userId: String) {
            events += "notices"
        }

        override suspend fun markDeletionInFlight(userId: String) = Unit
        override suspend fun markDeletionUncertain(userId: String) = Unit
        override suspend fun markDeletionConfirmed(userId: String) = Unit
        override suspend fun clearDeletion(userId: String) = Unit
        override suspend fun saveUnsentChanges(count: Int) = Unit
        override suspend fun completeDeletion(userId: String) = Unit
        override suspend fun confirmAlive(userId: String, startedAtMillis: Long) = Unit
        override suspend fun settleInFlightDeletion() = Unit
    }

    private fun accounts(failure: AuthError? = null) = object : AccountRepository {
        override suspend fun syncAccount(): Account = error("unused")
        override suspend fun updateDisplayName(displayName: String) = Unit
        override suspend fun changeEmail(newEmail: String, currentPassword: String) = Unit
        override suspend fun changePassword(currentPassword: String, newPassword: String) = Unit
        override suspend fun deleteAccount(currentPassword: String?) {
            events += "server:${currentPassword ?: "none"}"
            failure?.let { throw it }
        }
    }

    @Test
    fun `local data is erased only after the server and the session ends last`() = runTest {
        DeleteUserAccountUseCase(accounts(), auth, eraser, notices)("secret-pass-1")

        assertEquals(listOf("server:secret-pass-1", "erase:user-1", "notices", "invalidate"), events)
    }

    @Test
    fun `a failure or an uncertain answer erases nothing and keeps the session`() = runTest {
        listOf(
            AuthError.CurrentPasswordIncorrect(),
            AuthError.ServiceUnavailable(),
            AuthError.Network(),
            AuthError.Unknown(IllegalStateException()),
        ).forEach { failure ->
            events.clear()

            assertFailsWith<AuthError> { DeleteUserAccountUseCase(accounts(failure), auth, eraser, notices)(null) }

            assertEquals(listOf("server:none"), events)
        }
    }

    @Test
    fun `a failure while erasing still ends the session`() = runTest {
        eraser.failWith = IllegalStateException("disk")

        DeleteUserAccountUseCase(accounts(), auth, eraser, notices)(null)

        assertEquals(listOf("server:none", "erase:user-1", "notices", "invalidate"), events)
    }
}
