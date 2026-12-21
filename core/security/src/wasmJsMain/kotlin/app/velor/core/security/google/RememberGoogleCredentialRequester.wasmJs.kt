package app.velor.core.security.google

import androidx.compose.runtime.Composable
import app.velor.core.domain.provider.GoogleCredentialRequester

@Composable
actual fun rememberGoogleCredentialRequester(): GoogleCredentialRequester = UnavailableGoogleCredentialRequester
