package app.velor.core.domain.finance.provider

import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/** Source of "today" (device date and time zone) and "now" for the callers of the pure finance rules. */
interface FinanceClock {
    fun today(): LocalDate

    fun now(): Instant
}
