package app.velor.core.security.google

import app.velor.core.domain.model.auth.GoogleCredentialResult
import app.velor.core.domain.model.auth.GoogleNonce
import app.velor.core.domain.provider.GoogleCredentialRequester

internal object UnavailableGoogleCredentialRequester : GoogleCredentialRequester {
    override suspend fun request(nonce: GoogleNonce): GoogleCredentialResult = GoogleCredentialResult.Unavailable
}
