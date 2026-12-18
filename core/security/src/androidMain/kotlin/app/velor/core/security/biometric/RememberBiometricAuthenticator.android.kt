package app.velor.core.security.biometric

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity

@Composable
actual fun rememberBiometricAuthenticator(
    availabilityProvider: BiometricAvailabilityProvider,
): BiometricAuthenticator {
    val activity = LocalContext.current.findFragmentActivity()
    return remember(activity, availabilityProvider) {
        AndroidBiometricAuthenticator(activity, availabilityProvider)
    }
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> error("rememberBiometricAuthenticator requires a composition hosted by a FragmentActivity")
}
