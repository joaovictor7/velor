package app.velor.core.auth.usecase

import app.velor.core.domain.repository.AuthRepository

class SendPasswordResetUseCase(private val authRepository: AuthRepository) {
    suspend operator fun invoke(email: String) = authRepository.sendPasswordReset(email.trim())
}
