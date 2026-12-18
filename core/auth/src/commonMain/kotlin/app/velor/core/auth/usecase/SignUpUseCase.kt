package app.velor.core.auth.usecase

import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.util.PasswordPolicy

class SignUpUseCase(
    private val authRepository: AuthRepository,
    private val syncAccountBestEffort: SyncAccountBestEffortUseCase,
) {

    /** Throws [AuthError.WeakPassword] without calling the server when [password] breaks the [PasswordPolicy]. */
    suspend operator fun invoke(displayName: String, email: String, password: String) {
        if (!PasswordPolicy.isValid(password)) throw AuthError.WeakPassword()
        authRepository.signUp(displayName.trim(), email.trim(), password)
        syncAccountBestEffort()
    }
}
