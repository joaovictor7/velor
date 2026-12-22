package app.velor.core.auth.usecase

import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.consent.ConsentVersion
import app.velor.core.domain.provider.LegalDocumentsProvider
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.repository.ConsentRepository

class AcceptConsentsUseCase(
    private val authRepository: AuthRepository,
    private val consentRepository: ConsentRepository,
    private val legalDocumentsProvider: LegalDocumentsProvider,
    private val syncAccountBestEffort: SyncAccountBestEffortUseCase,
) {

    /**
     * Accepts the pending documents of the signed-in user, always in the versions embedded in the app. Does nothing
     * when nothing is pending. When the server requires another version it reloads the account state once and throws
     * [AuthError.ConsentVersionMismatch].
     */
    suspend operator fun invoke() {
        val consent = (authRepository.authState.value as? AuthState.SignedIn)?.user?.consent ?: return
        val legal = legalDocumentsProvider.documents
        val accepted = consent.pending.map { ConsentVersion(it.document, legal.version(it.document)) }
        if (accepted.isEmpty()) return
        try {
            consentRepository.accept(accepted)
        } catch (error: AuthError.ConsentVersionMismatch) {
            syncAccountBestEffort()
            throw error
        }
    }
}
