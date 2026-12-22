package app.velor.core.security.google

import app.velor.core.domain.model.auth.GoogleCredentialResult
import kotlinx.cinterop.ExperimentalForeignApi
import swiftPMImport.Velor.core.core.security.kGIDSignInErrorCodeCanceled
import swiftPMImport.Velor.core.core.security.kGIDSignInErrorCodeEMM
import swiftPMImport.Velor.core.core.security.kGIDSignInErrorCodeKeychain
import swiftPMImport.Velor.core.core.security.kGIDSignInErrorCodeUnknown
import swiftPMImport.Velor.core.core.security.kGIDSignInErrorDomain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

@OptIn(ExperimentalForeignApi::class)
class GoogleSignInErrorMapperTest {

    @Test
    fun `GIVEN the cancelled code of the SDK WHEN mapping THEN the result is cancelled`() {
        assertEquals(
            GoogleCredentialResult.Cancelled,
            googleSignInErrorResult(kGIDSignInErrorDomain, kGIDSignInErrorCodeCanceled),
        )
    }

    @Test
    fun `GIVEN the keychain or management codes of the SDK WHEN mapping THEN Google is unavailable`() {
        assertEquals(
            GoogleCredentialResult.Unavailable,
            googleSignInErrorResult(kGIDSignInErrorDomain, kGIDSignInErrorCodeKeychain),
        )
        assertEquals(
            GoogleCredentialResult.Unavailable,
            googleSignInErrorResult(kGIDSignInErrorDomain, kGIDSignInErrorCodeEMM),
        )
    }

    @Test
    fun `GIVEN any other code of the SDK WHEN mapping THEN the result is a failure`() {
        assertIs<GoogleCredentialResult.Failure>(
            googleSignInErrorResult(kGIDSignInErrorDomain, kGIDSignInErrorCodeUnknown),
        )
    }

    @Test
    fun `GIVEN the cancelled code in another domain WHEN mapping THEN the result is a failure`() {
        assertIs<GoogleCredentialResult.Failure>(
            googleSignInErrorResult("NSURLErrorDomain", kGIDSignInErrorCodeCanceled),
        )
    }
}
