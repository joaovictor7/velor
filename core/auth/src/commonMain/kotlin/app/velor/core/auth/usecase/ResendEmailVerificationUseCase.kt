package app.velor.core.auth.usecase

import app.velor.core.domain.repository.AuthRepository

class ResendEmailVerificationUseCase(private val authRepository: AuthRepository) {
    suspend operator fun invoke() = authRepository.resendVerification()
}
