package app.velor.core.auth.usecase

import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.StartDestination
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.repository.BffEndpointRepository
import kotlinx.coroutines.flow.first

class ResolveStartDestinationUseCase(
    private val authRepository: AuthRepository,
    private val endpointRepository: BffEndpointRepository,
) {

    /**
     * Decides where the app starts from the restored session, without waiting for the network: a cached user
     * opens the app right away and a rejected session is handled later by the auth state. After
     * [AuthState.Unavailable] the restore is tried again.
     */
    suspend operator fun invoke(): StartDestination {
        if (endpointRepository.getBaseUrl().isBlank()) return StartDestination.UNAVAILABLE
        if (authRepository.authState.value is AuthState.Unavailable) authRepository.retryRestore()
        return when (val state = authRepository.authState.first { it !is AuthState.Loading }) {
            is AuthState.Loading, is AuthState.SignedOut -> StartDestination.LOGIN
            is AuthState.Unavailable -> StartDestination.UNAVAILABLE
            is AuthState.SignedIn -> state.user.startDestination
        }
    }
}
