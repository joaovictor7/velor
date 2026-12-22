package app.velor.core.security.google

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.velor.core.domain.model.auth.GoogleCredentialResult
import app.velor.core.domain.model.auth.GoogleNonce

actual val googleOfficialButtonSupported: Boolean = false

@Composable
actual fun GoogleOfficialButton(
    nonce: GoogleNonce,
    dark: Boolean,
    visible: Boolean,
    onResult: (GoogleCredentialResult) -> Unit,
    modifier: Modifier,
    fallback: @Composable (GoogleButtonStatus) -> Unit,
) = Unit
