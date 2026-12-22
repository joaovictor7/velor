package app.velor.core.analytic.event

import app.velor.core.common.error.ReportableMessage
import app.velor.core.domain.model.auth.AuthError

/**
 * Stand-in for an exception in reports and logs: keeps the type name and the stack, and the message only when the
 * original is a [ReportableMessage].
 */
class SanitizedException internal constructor(
    val description: String,
    cause: Throwable?,
) : Exception(description, cause) {

    internal var frames: List<String> = emptyList()

    override val message: String
        get() = if (frames.isEmpty()) description else description + "\n" + frames.joinToString("\n")
}

/** Copies the exception with its causes and suppressed ones, keeping only the messages of [ReportableMessage]. */
fun Throwable.sanitizedForReport(): Throwable = sanitize()

internal fun Throwable.sanitize(): SanitizedException = sanitize(depth = 0, budget = intArrayOf(MAX_NODES))

internal fun Throwable.isExpectedAuthError() = when (this) {
    is AuthError.Unknown, is AuthError.ServiceUnavailable, is AuthError.AppNotVerified -> false
    is AuthError -> true
    else -> false
}

internal expect fun Throwable.copyStackTo(target: SanitizedException)

private const val MAX_CHAIN_DEPTH = 8
private const val MAX_NODES = 32

private fun Throwable.sanitize(depth: Int, budget: IntArray): SanitizedException {
    budget[0] -= 1
    val type = this::class.simpleName ?: "Throwable"
    val text = message
    val description = if (this is ReportableMessage && !text.isNullOrBlank()) "$type: $text" else type
    val canGoDeeper = depth + 1 < MAX_CHAIN_DEPTH
    val sanitizedCause = cause?.takeIf { it !== this && canGoDeeper && budget[0] > 0 }?.sanitize(depth + 1, budget)
    val sanitized = SanitizedException(description, sanitizedCause)
    copyStackTo(sanitized)
    if (canGoDeeper) {
        for (suppressed in suppressedExceptions) {
            if (budget[0] <= 0) break
            sanitized.addSuppressed(suppressed.sanitize(depth + 1, budget))
        }
    }
    return sanitized
}
