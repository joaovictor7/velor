package app.velor.core.domain.provider

interface GoogleSignInSupport {

    /** Whether this build and platform can ask for a Google credential at all. */
    val isAvailable: Boolean

    /** Forgets the credential selection kept by the platform so the next sign-in asks again; never throws. */
    suspend fun clearCredentialState()
}
