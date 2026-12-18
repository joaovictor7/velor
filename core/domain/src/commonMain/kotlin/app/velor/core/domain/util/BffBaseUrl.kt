package app.velor.core.domain.util

object BffBaseUrl {
    private const val MAX_PORT = 65535
    private const val LABEL = "[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?"
    private val pattern = Regex(
        pattern = "^(https?)://($LABEL(?:\\.$LABEL)*)(?::([0-9]{1,5}))?$",
        option = RegexOption.IGNORE_CASE,
    )

    /** Returns the origin (scheme, host, optional port, no trailing slash), or null when [raw] is not a valid URL. */
    fun normalize(raw: String): String? {
        val match = pattern.matchEntire(raw.trim().trimEnd('/')) ?: return null
        val (scheme, host, port) = match.destructured
        if (port.isNotEmpty() && port.toInt() !in 1..MAX_PORT) return null
        val portSuffix = if (port.isEmpty()) "" else ":$port"
        return "${scheme.lowercase()}://$host$portSuffix"
    }
}
