package app.velor.core.security.google

import app.velor.core.domain.provider.GoogleSignInSupport

internal class UnavailableGoogleSignInSupport : GoogleSignInSupport {
    override val isAvailable = false

    override suspend fun clearCredentialState() = Unit
}
