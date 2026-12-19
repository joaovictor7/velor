package app.velor.core.domain.util

private val emailPattern = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

private const val MIN_DISPLAY_NAME_LENGTH = 2

fun String.isValidEmail() = emailPattern.matches(trim())

fun String.isValidDisplayName() = trim().length >= MIN_DISPLAY_NAME_LENGTH
