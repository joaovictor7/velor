package app.velor.core.domain.provider

import app.velor.core.domain.model.auth.GoogleCredentialResult
import app.velor.core.domain.model.auth.GoogleNonce

/** Asks the platform for a Google ID token; it is bound to the screen that shows the system sheet. */
interface GoogleCredentialRequester {

    /**
     * Sends [GoogleNonce.hashed] to Google and returns the token with [GoogleNonce.raw]. Cancelling the calling
     * coroutine dismisses the sheet where the platform allows it; every other outcome is a [GoogleCredentialResult],
     * never an exception.
     */
    suspend fun request(nonce: GoogleNonce): GoogleCredentialResult
}
