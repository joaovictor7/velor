package app.velor.core.auth.usecase

import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.repository.AuthRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

class SyncAccountBestEffortUseCase(
    private val authRepository: AuthRepository,
    private val syncAccount: SyncAccountUseCase,
) {

    /**
     * Syncs the account right after the session is established and never throws an [AuthError]: a rejected session
     * is cleared and any other failure is ignored. It runs to completion even when the caller is cancelled, because
     * the auth state change that follows a sign-in destroys the screen that started it.
     */
    suspend operator fun invoke() = withContext(NonCancellable) {
        try {
            syncAccount()
        } catch (error: AuthError.InvalidSession) {
            authRepository.invalidateSession()
        } catch (error: AuthError) {
            Unit
        }
    }
}
