package app.velor.core.auth.usecase

import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.repository.AccountNoticeRepository
import app.velor.core.domain.repository.AccountRepository
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.repository.UserDataEraser
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

class DeleteUserAccountUseCase(
    private val accounts: AccountRepository,
    private val authRepository: AuthRepository,
    eraser: UserDataEraser,
    private val notices: AccountNoticeRepository,
) {
    private val cleanup = AccountDataCleanup(eraser, notices)

    /**
     * Deletes the account on the server and, only after it confirms, erases what this device keeps and ends the
     * session. It runs to the end even if the caller is cancelled. A marker is written before the request: a certain
     * refusal removes it and erases nothing; an uncertain answer leaves it, so a later refusal of the session erases
     * the data of the user. Throws the error of the server.
     */
    suspend operator fun invoke(currentPassword: String?) {
        withContext(NonCancellable) { deleteAndErase(currentPassword) }
    }

    private suspend fun deleteAndErase(currentPassword: String?) {
        val userId = (authRepository.authState.value as? AuthState.SignedIn)?.user?.userId
        val earlierAttempt = userId != null && notices.get().deletionOf(userId) != null
        if (userId != null) notices.markDeletionInFlight(userId)
        try {
            accounts.deleteAccount(currentPassword)
        } catch (error: Throwable) {
            if (userId != null && error !is CancellationException) settleAfterFailure(userId, error, earlierAttempt)
            throw error
        }
        try {
            if (userId != null) cleanup.eraseAll(userId)
        } finally {
            authRepository.invalidateSession()
        }
    }

    private suspend fun settleAfterFailure(userId: String, error: Throwable, earlierAttempt: Boolean) {
        when {
            error is AuthError.AccountNotFound -> Unit
            error.isCertainRefusal() -> notices.clearDeletion(userId)
            error.isRefusalOfThisRequest() && !earlierAttempt -> notices.clearDeletion(userId)
            else -> {
                notices.markDeletionUncertain(userId)
                if (error is AuthError.InvalidSession) cleanup.onSessionRefused(userId)
            }
        }
    }

    private fun Throwable.isRefusalOfThisRequest() =
        this is AuthError.InvalidSession || this is AuthError.AppNotVerified

    private fun Throwable.isCertainRefusal() = this is AuthError.CurrentPasswordIncorrect ||
        this is AuthError.PasswordNotSet || this is AuthError.TooManyRequests ||
        this is AuthError.EndpointNotConfigured || this is AuthError.WeakPassword ||
        this is AuthError.InvalidCredentials
}
