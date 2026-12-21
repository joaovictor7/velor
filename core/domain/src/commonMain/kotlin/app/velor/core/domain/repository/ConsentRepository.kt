package app.velor.core.domain.repository

import app.velor.core.domain.model.consent.ConsentStatus
import app.velor.core.domain.model.consent.ConsentVersion

/** Every failing operation throws an [app.velor.core.domain.model.auth.AuthError]. */
interface ConsentRepository {

    /**
     * Records the acceptance of [accepted] and refreshes the consent kept with the session.
     * Throws `ConsentVersionMismatch` when the server requires another version of a document.
     */
    suspend fun accept(accepted: List<ConsentVersion>): ConsentStatus
}
