package app.velor.core.security.google

import app.velor.core.domain.model.auth.GoogleCredentialResult
import kotlinx.cinterop.ExperimentalForeignApi
import swiftPMImport.Velor.core.core.security.kGIDSignInErrorCodeCanceled
import swiftPMImport.Velor.core.core.security.kGIDSignInErrorCodeEMM
import swiftPMImport.Velor.core.core.security.kGIDSignInErrorCodeKeychain
import swiftPMImport.Velor.core.core.security.kGIDSignInErrorDomain

internal class GoogleSignInException(domain: String?, code: Long) :
    Exception("Google sign-in failed (domain=$domain, code=$code)")

@OptIn(ExperimentalForeignApi::class)
internal fun googleSignInErrorResult(domain: String?, code: Long): GoogleCredentialResult {
    if (domain != kGIDSignInErrorDomain) return GoogleCredentialResult.Failure(GoogleSignInException(domain, code))
    return when (code) {
        kGIDSignInErrorCodeCanceled -> GoogleCredentialResult.Cancelled
        kGIDSignInErrorCodeKeychain,
        kGIDSignInErrorCodeEMM -> GoogleCredentialResult.Unavailable
        else -> GoogleCredentialResult.Failure(GoogleSignInException(domain, code))
    }
}
