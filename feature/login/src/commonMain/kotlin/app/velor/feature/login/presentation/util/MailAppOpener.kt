package app.velor.feature.login.presentation.util

import androidx.compose.runtime.Composable

internal fun interface MailAppOpener {
    /** Returns whether an e-mail app was launched. */
    fun open(): Boolean
}

/** Returns `null` where the platform has no e-mail app to open (Web). */
@Composable
internal expect fun rememberMailAppOpener(): MailAppOpener?
