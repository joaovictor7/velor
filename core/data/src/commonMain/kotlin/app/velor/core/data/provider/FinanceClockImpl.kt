package app.velor.core.data.provider

import app.velor.core.domain.finance.provider.FinanceClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

internal class FinanceClockImpl : FinanceClock {

    override fun today(): LocalDate = now().toLocalDateTime(TimeZone.currentSystemDefault()).date

    override fun now(): Instant = Clock.System.now()

    // A coroutine delay does not count the time the device sleeps, so the date is checked again every minute.
    override fun observeToday(): Flow<LocalDate> = flow {
        while (true) {
            emit(today())
            delay(RECHECK_INTERVAL)
        }
    }.distinctUntilChanged()

    private companion object {
        val RECHECK_INTERVAL = 1.minutes
    }
}
