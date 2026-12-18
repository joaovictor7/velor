package app.velor.core.auth.usecase

import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.StartDestination
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.repository.BffEndpointRepository
import kotlinx.coroutines.flow.first
import kotlin.coroutines.cancellation.CancellationException

class ResolveStartDestinationUseCase(
    private val authRepository: AuthRepository,
    private val syncAccount: SyncAccountUseCase,
    private val endpointRepository: BffEndpointRepository,
) {

    /**
     * Waits for the stored session to be restored and decides where the app starts. A rejected session is
     * cleared, and a network failure while syncing the account does not block the user.
     */
    suspend operator fun invoke(): StartDestination {
        if (endpointRepository.getBaseUrl().isBlank()) return StartDestination.UNAVAILABLE
        return when (val state = authRepository.authState.first { it !is AuthState.Loading }) {
            is AuthState.Loading, is AuthState.SignedOut -> StartDestination.LOGIN
            is AuthState.SignedIn ->
                if (state.user.requiresEmailVerification) StartDestination.CHECK_EMAIL else syncDestination()
        }
    }

    private suspend fun syncDestination(): StartDestination = try {
        syncAccount()
        StartDestination.HOME
    } catch (error: CancellationException) {
        throw error
    } catch (error: AuthError.InvalidSession) {
        authRepository.invalidateSession()
        StartDestination.LOGIN
    } catch (error: AuthError.EndpointNotConfigured) {
        StartDestination.UNAVAILABLE
    } catch (error: AuthError) {
        StartDestination.HOME
    }
}
