package app.velor.core.auth.usecase

import app.velor.core.domain.repository.AuthRepository

class ConfirmEmailVerifiedUseCase(private val authRepository: AuthRepository) {

    /** Renews the session and returns whether the e-mail is now verified. */
    suspend operator fun invoke(): Boolean = authRepository.refreshEmailVerified()
}
