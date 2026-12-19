package app.velor.feature.login.presentation.ui.checkemail.viewmodel

internal const val RESEND_COOLDOWN_SECONDS = 60

internal data class CheckEmailUiState(
    val email: String = "",
    val isConfirming: Boolean = false,
    val isResending: Boolean = false,
    val isLeaving: Boolean = false,
    val resendSeconds: Int = RESEND_COOLDOWN_SECONDS,
    val showNotVerifiedNote: Boolean = false,
) {
    val isBusy get() = isConfirming || isResending || isLeaving

    fun setEmail(email: String) = copy(email = email)

    fun setConfirming(confirming: Boolean) = copy(isConfirming = confirming)

    fun setResending(resending: Boolean) = copy(isResending = resending)

    fun setLeaving(leaving: Boolean) = copy(isLeaving = leaving)

    fun setResendSeconds(seconds: Int) = copy(resendSeconds = seconds)

    fun setNotVerifiedNote(show: Boolean) = copy(showNotVerifiedNote = show)
}
