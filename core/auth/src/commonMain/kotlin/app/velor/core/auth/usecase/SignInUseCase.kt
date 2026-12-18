package app.velor.core.auth.usecase

import app.velor.core.domain.repository.AuthRepository

class SignInUseCase(private val authRepository: AuthRepository) {
    suspend operator fun invoke(email: String, password: String) =
        authRepository.signIn(email.trim(), password)
}
