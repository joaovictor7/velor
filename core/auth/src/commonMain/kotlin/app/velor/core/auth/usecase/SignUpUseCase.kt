package app.velor.core.auth.usecase

import app.velor.contract.auth.PasswordPolicy
import app.velor.core.auth.util.isPasswordAllowed
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.repository.AuthRepository
import kotlin.coroutines.cancellation.CancellationException

class SignUpUseCase(
    private val authRepository: AuthRepository,
    private val syncAccountBestEffort: SyncAccountBestEffortUseCase,
) {

    /**
     * Throws [AuthError.WeakPassword] without calling the server when [password] breaks the contract
     * [PasswordPolicy] or exceeds the maximum length. When the server answers `SERVICE_UNAVAILABLE` the account may
     * already exist, so it signs in with the same credentials before giving up and rethrows the original error if
     * that also fails.
     */
    suspend operator fun invoke(displayName: String, email: String, password: String) {
        if (!isPasswordAllowed(password)) throw AuthError.WeakPassword()
        val trimmedEmail = email.trim()
        try {
            authRepository.signUp(displayName.trim(), trimmedEmail, password)
        } catch (error: AuthError) {
            if (error !is AuthError.ServiceUnavailable) throw error
            signInAfterUnavailable(trimmedEmail, password, error)
        }
        syncAccountBestEffort()
    }

    private suspend fun signInAfterUnavailable(email: String, password: String, original: AuthError) {
        try {
            authRepository.signIn(email, password)
        } catch (error: CancellationException) {
            throw error
        } catch (ignored: Exception) {
            throw original
        }
    }
}
