package app.velor.feature.login.presentation.util

private val emailPattern = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

internal fun String.isValidEmail() = emailPattern.matches(trim())
