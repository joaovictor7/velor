package app.velor.core.auth.util

import app.velor.contract.auth.PasswordPolicy

data class PasswordRequirements(
    val hasMinLength: Boolean,
    val hasLetter: Boolean,
    val hasNumber: Boolean,
) {
    val allMet get() = hasMinLength && hasLetter && hasNumber
}

const val MAX_PASSWORD_LENGTH = 256

fun isPasswordAllowed(password: String) =
    PasswordPolicy.isSatisfiedBy(password) && password.length <= MAX_PASSWORD_LENGTH

fun passwordRequirements(password: String) = PasswordRequirements(
    hasMinLength = password.length >= PasswordPolicy.MIN_LENGTH,
    hasLetter = password.any { it.isLetter() },
    hasNumber = password.any { it.isDigit() },
)
