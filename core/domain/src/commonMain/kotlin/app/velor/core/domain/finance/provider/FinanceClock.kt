package app.velor.core.domain.finance.provider

import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/** Source of "today" (device date and time zone) and "now" for the callers of the pure finance rules. */
interface FinanceClock {
    fun today(): LocalDate

    fun now(): Instant

    /** The current date, renewed when it changes (midnight, or the device waking up after the date moved). */
    fun observeToday(): Flow<LocalDate>

    /** Checks the date at once (the app came back to the foreground) instead of waiting for the next periodic check. */
    fun recheckToday() {}
}
