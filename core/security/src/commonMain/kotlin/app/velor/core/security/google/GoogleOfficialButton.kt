package app.velor.core.security.google

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.velor.core.domain.model.auth.GoogleCredentialResult
import app.velor.core.domain.model.auth.GoogleNonce

enum class GoogleButtonStatus { Loading, Unavailable }

/** True where Google only returns a token through a button it draws itself (Web); false elsewhere. */
expect val googleOfficialButtonSupported: Boolean

/**
 * The provider's own sign-in button. [nonce] is sent hashed to Google when the button is armed and comes back raw in
 * the [GoogleCredentialResult.Success] delivered to [onResult]; a new [nonce] re-arms it. While the provider script
 * is not ready, [fallback] is shown. [visible] false takes the HTML element off the screen. Does nothing where
 * [googleOfficialButtonSupported] is false.
 */
@Composable
expect fun GoogleOfficialButton(
    nonce: GoogleNonce,
    dark: Boolean,
    visible: Boolean,
    onResult: (GoogleCredentialResult) -> Unit,
    modifier: Modifier = Modifier,
    fallback: @Composable (GoogleButtonStatus) -> Unit,
)
