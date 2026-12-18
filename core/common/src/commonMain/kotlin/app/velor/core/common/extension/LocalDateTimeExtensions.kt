package app.velor.core.common.extension

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.format
import kotlinx.datetime.format.FormatStringsInDatetimeFormats
import kotlinx.datetime.format.byUnicodePattern
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

val Long.fromUnixToDateTime: LocalDateTime
    get() = Instant.fromEpochSeconds(this).toLocalDateTime(TimeZone.currentSystemDefault())

val Long.fromSecondsToDateTime: LocalDateTime
    get() = fromUnixToDateTime

/** Parses this text with a Unicode pattern; locale-dependent directives (month and weekday names) throw at runtime. */
@OptIn(FormatStringsInDatetimeFormats::class)
fun String.fromStringToDateTime(format: String): LocalDateTime {
    return LocalDateTime.parse(this, LocalDateTime.Format { byUnicodePattern(format) })
}

/** Formats this date-time with a Unicode pattern; same restrictions as [fromStringToDateTime]. */
@OptIn(FormatStringsInDatetimeFormats::class)
fun LocalDateTime.fromDateTimeToString(format: String): String {
    return this.format(LocalDateTime.Format { byUnicodePattern(format) })
}
