package app.velor.core.security.google

import androidx.compose.runtime.Composable
import app.velor.core.domain.provider.GoogleCredentialRequester

/**
 * Creates a [GoogleCredentialRequester] bound to the platform host of the composition.
 *
 * On Android it uses the Activity that hosts the composition and reports unavailable when there is none.
 * On iOS it presents from the top view controller and reports unavailable when the build has no Google
 * configuration. On Web every request reports unavailable: the token comes from [GoogleOfficialButton].
 */
@Composable
expect fun rememberGoogleCredentialRequester(): GoogleCredentialRequester
