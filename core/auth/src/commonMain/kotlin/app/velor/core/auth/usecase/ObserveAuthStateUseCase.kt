package app.velor.core.auth.usecase

import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.repository.AuthRepository
import kotlinx.coroutines.flow.StateFlow

class ObserveAuthStateUseCase(private val authRepository: AuthRepository) {
    operator fun invoke(): StateFlow<AuthState> = authRepository.authState
}
