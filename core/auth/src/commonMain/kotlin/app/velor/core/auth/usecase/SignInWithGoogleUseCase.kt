package app.velor.core.auth.usecase

import app.velor.core.auth.util.GoogleNonceGenerator
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.auth.GoogleCredentialResult
import app.velor.core.domain.provider.GoogleCredentialRequester
import app.velor.core.domain.repository.AuthRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

class SignInWithGoogleUseCase(
    private val authRepository: AuthRepository,
    private val syncAccountBestEffort: SyncAccountBestEffortUseCase,
    private val nonceGenerator: GoogleNonceGenerator,
) {

    /**
     * Asks [requester] for a Google credential with a fresh nonce and, when it comes, establishes the session like the
     * password sign-in does. A cancelled sheet is [GoogleSignInOutcome.CANCELLED], not an error; the other failures
     * throw an [AuthError]. Once the BFF answers, it runs to the end even if the caller is cancelled.
     */
    suspend operator fun invoke(requester: GoogleCredentialRequester): GoogleSignInOutcome =
        when (val credential = requester.request(nonceGenerator.generate())) {
            is GoogleCredentialResult.Success -> {
                withContext(NonCancellable) {
                    authRepository.signInWithGoogle(credential.idToken, credential.nonce)
                    syncAccountBestEffort()
                }
                GoogleSignInOutcome.SIGNED_IN
            }
            GoogleCredentialResult.Cancelled -> GoogleSignInOutcome.CANCELLED
            GoogleCredentialResult.NoGoogleAccount -> throw AuthError.NoGoogleAccount()
            GoogleCredentialResult.Unavailable -> throw AuthError.GoogleSignInUnavailable()
            is GoogleCredentialResult.Failure -> throw AuthError.Unknown(credential.cause)
        }
}
