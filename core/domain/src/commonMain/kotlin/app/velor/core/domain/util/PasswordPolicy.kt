package app.velor.core.domain.util

object PasswordPolicy {
    const val MIN_LENGTH = 8

    /** A valid password has at least [MIN_LENGTH] characters, one letter and one digit. */
    fun isValid(password: String) =
        password.length >= MIN_LENGTH && password.any { it.isLetter() } && password.any { it.isDigit() }
}
