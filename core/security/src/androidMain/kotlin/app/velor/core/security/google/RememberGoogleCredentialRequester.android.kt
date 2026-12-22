package app.velor.core.security.google

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import app.velor.core.domain.provider.GoogleCredentialRequester

@Composable
actual fun rememberGoogleCredentialRequester(): GoogleCredentialRequester {
    val context = LocalContext.current
    val activity = context.findActivity()
    return remember(activity) {
        if (activity == null) {
            UnavailableGoogleCredentialRequester
        } else {
            AndroidGoogleCredentialRequester(activity, activity.googleWebClientId())
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
