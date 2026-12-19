package app.velor.core.auth.usecase

import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.repository.AccountNoticeRepository
import app.velor.core.domain.repository.AccountRepository
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.repository.UserDataEraser
import co.touchlab.kermit.Logger
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

class DeleteUserAccountUseCase(
    private val accounts: AccountRepository,
    private val authRepository: AuthRepository,
    private val eraser: UserDataEraser,
    private val notices: AccountNoticeRepository,
) {
    /**
     * Deletes the account on the server and, only after it succeeds, erases what this device keeps and ends the
     * session. A failure or an uncertain answer from the server throws and leaves everything on the device untouched.
     */
    suspend operator fun invoke(currentPassword: String?) {
        val userId = (authRepository.authState.value as? AuthState.SignedIn)?.user?.userId
        accounts.deleteAccount(currentPassword)
        withContext(NonCancellable) {
            try {
                if (userId != null) bestEffort { eraser.erase(userId) }
                bestEffort { notices.clear() }
            } finally {
                authRepository.invalidateSession()
            }
        }
    }

    private suspend fun bestEffort(step: suspend () -> Unit) {
        try {
            step()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Logger.withTag("DeleteAccount").e { "Local cleanup failed: ${error::class.simpleName}" }
        }
    }
}
