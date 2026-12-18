package app.velor.feature.login.presentation.util

private val emailPattern = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

internal fun String.isValidEmail() = emailPattern.matches(trim())

private const val MIN_DISPLAY_NAME_LENGTH = 2

internal fun String.isValidDisplayName() = trim().length >= MIN_DISPLAY_NAME_LENGTH
