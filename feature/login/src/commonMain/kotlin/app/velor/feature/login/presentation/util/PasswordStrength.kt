package app.velor.feature.login.presentation.util

import app.velor.core.domain.util.PasswordPolicy

internal enum class PasswordStrength { Empty, Weak, Good, Strong }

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

private const val STRONG_PASSWORD_LENGTH = 12

internal fun passwordStrength(password: String): PasswordStrength = when {
    password.isEmpty() -> PasswordStrength.Empty
    !passwordRequirements(password).allMet -> PasswordStrength.Weak
    password.length >= STRONG_PASSWORD_LENGTH || password.any { !it.isLetterOrDigit() } -> PasswordStrength.Strong
    else -> PasswordStrength.Good
}
