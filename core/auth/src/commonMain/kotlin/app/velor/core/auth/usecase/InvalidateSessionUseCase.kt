package app.velor.core.auth.usecase

import app.velor.core.domain.repository.AuthRepository

class InvalidateSessionUseCase(private val authRepository: AuthRepository) {

    /** Clears the local session only, without revoking it on the server or on other devices. */
    suspend operator fun invoke() = authRepository.invalidateSession()
}
