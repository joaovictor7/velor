package app.velor.core.security.google

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import app.velor.core.domain.model.auth.GoogleCredentialResult
import app.velor.core.domain.model.auth.GoogleNonce
import app.velor.core.domain.provider.GoogleCredentialRequester
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class AndroidGoogleCredentialRequester(
    private val activity: Activity,
    private val webClientId: String?,
) : GoogleCredentialRequester {

    override suspend fun request(nonce: GoogleNonce): GoogleCredentialResult {
        val serverClientId = webClientId ?: return GoogleCredentialResult.Unavailable
        val option = GetSignInWithGoogleOption.Builder(serverClientId).setNonce(nonce.hashed).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        return try {
            val response = withContext(Dispatchers.Main.immediate) {
                CredentialManager.create(activity).getCredential(activity, request)
            }
            response.credential.toResult(nonce)
        } catch (error: GetCredentialCancellationException) {
            GoogleCredentialResult.Cancelled
        } catch (error: NoCredentialException) {
            GoogleCredentialResult.NoGoogleAccount
        } catch (error: GetCredentialProviderConfigurationException) {
            GoogleCredentialResult.Unavailable
        } catch (error: GetCredentialUnsupportedException) {
            GoogleCredentialResult.Unavailable
        } catch (error: GetCredentialException) {
            GoogleCredentialResult.Failure(error)
        }
    }

    private fun androidx.credentials.Credential.toResult(nonce: GoogleNonce): GoogleCredentialResult {
        if (this !is CustomCredential || type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            return GoogleCredentialResult.Failure(null)
        }
        return try {
            GoogleCredentialResult.Success(GoogleIdTokenCredential.createFrom(data).idToken, nonce.raw)
        } catch (error: GoogleIdTokenParsingException) {
            GoogleCredentialResult.Failure(error)
        }
    }
}
