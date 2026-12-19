package app.velor.core.analytic.event

import app.velor.core.domain.model.auth.AuthError

internal class SanitizedException(description: String) : Exception(description)

private const val MAX_CHAIN_DEPTH = 8
private val bodyDerivedMarkers =
    listOf("Serialization", "JsonConvert", "JsonDecoding", "ContentConvert", "MissingField")

internal fun Throwable.sanitizedForReport(): Throwable {
    val chain = generateSequence(this) { error -> error.cause?.takeIf { it !== error } }.take(MAX_CHAIN_DEPTH).toList()
    if (chain.none { it.isBodyDerived() }) return this
    return SanitizedException(chain.joinToString(" caused by ") { it::class.simpleName ?: "Throwable" })
}

internal fun Throwable.isExpectedAuthError() = when (this) {
    is AuthError.Unknown, is AuthError.ServiceUnavailable -> false
    is AuthError -> true
    else -> false
}

private fun Throwable.isBodyDerived(): Boolean {
    val name = this::class.simpleName.orEmpty()
    return bodyDerivedMarkers.any { name.contains(it) }
}
