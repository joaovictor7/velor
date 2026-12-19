package app.velor.core.auth.usecase

import app.velor.core.domain.repository.AuthRepository

class SignInUseCase(
    private val authRepository: AuthRepository,
    private val syncAccountBestEffort: SyncAccountBestEffortUseCase,
) {
    suspend operator fun invoke(email: String, password: String) {
        authRepository.signIn(email.trim(), password)
        syncAccountBestEffort()
    }
}
