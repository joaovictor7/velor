package app.velor.feature.login.presentation.util

import app.velor.contract.auth.PasswordPolicy

internal data class PasswordRequirements(
    val hasMinLength: Boolean,
    val hasLetter: Boolean,
    val hasNumber: Boolean,
) {
    val allMet get() = hasMinLength && hasLetter && hasNumber
}

internal fun passwordRequirements(password: String) = PasswordRequirements(
    hasMinLength = password.length >= PasswordPolicy.MIN_LENGTH,
    hasLetter = password.any { it.isLetter() },
    hasNumber = password.any { it.isDigit() },
)
