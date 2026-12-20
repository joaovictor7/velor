package app.velor.core.auth.usecase

import app.velor.core.domain.repository.AuthRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

class SignInUseCase(
    private val authRepository: AuthRepository,
    private val syncAccountBestEffort: SyncAccountBestEffortUseCase,
) {
    /** Runs to the end even if the caller is cancelled: the sign-in destroys the screen that started it. */
    suspend operator fun invoke(email: String, password: String) {
        withContext(NonCancellable) {
            authRepository.signIn(email.trim(), password)
            syncAccountBestEffort()
        }
    }
}
