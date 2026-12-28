package app.velor.feature.login.presentation.ui.welcome.viewmodel

import app.velor.core.domain.model.auth.GoogleNonce

internal data class WelcomeUiState(
    val showDevServer: Boolean = false,
    val googleAvailable: Boolean = false,
    val googleLoading: Boolean = false,
    val googleNonce: GoogleNonce? = null,
    val termsUrl: String? = null,
    val privacyUrl: String? = null,
    val unsentChanges: Int = 0,
    val keepSignedInAvailable: Boolean = false,
    val keepSignedIn: Boolean = false,
    val keepSignedInLocked: Boolean = false,
) {
    fun setShowDevServer(show: Boolean) = copy(showDevServer = show)

    fun setGoogleAvailable(available: Boolean) = copy(googleAvailable = available)

    fun setGoogleLoading(loading: Boolean) = copy(googleLoading = loading)

    fun setGoogleNonce(nonce: GoogleNonce) = copy(googleNonce = nonce)

    fun setUnsentChanges(count: Int) = copy(unsentChanges = count)

    fun setLegalUrls(termsUrl: String?, privacyUrl: String?) = copy(termsUrl = termsUrl, privacyUrl = privacyUrl)

    fun setKeepSignedInAvailable(available: Boolean) = copy(keepSignedInAvailable = available)

    fun setKeepSignedIn(keep: Boolean) = copy(keepSignedIn = keep)

    fun setKeepSignedInLocked(locked: Boolean) = copy(keepSignedInLocked = locked)
}
