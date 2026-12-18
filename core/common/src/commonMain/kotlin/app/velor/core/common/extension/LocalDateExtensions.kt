package app.velor.core.common.extension

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.format
import kotlinx.datetime.format.FormatStringsInDatetimeFormats
import kotlinx.datetime.format.byUnicodePattern
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

val Long.fromUnixToDate: LocalDate
    get() = Instant.fromEpochMilliseconds(this)
        .toLocalDateTime(TimeZone.UTC)
        .date

/** Formats this date with a Unicode pattern; locale-dependent directives (month and weekday names) throw at runtime. */
@OptIn(FormatStringsInDatetimeFormats::class)
fun LocalDate.fromDateToString(format: String): String {
    return this.format(LocalDate.Format { byUnicodePattern(format) })
}
