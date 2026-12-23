package app.velor.core.data.provider

import app.velor.core.domain.finance.provider.FinanceClock
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

internal open class FinanceClockImpl : FinanceClock {

    override fun today(): LocalDate = now().toLocalDateTime(TimeZoneContext.System.currentTimeZone()).date

    override fun now(): Instant = Clock.System.now()

    private val recheck = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    // A coroutine delay does not count the time the device sleeps, so the date is checked again every minute and
    // whenever the app returns to the foreground.
    override fun observeToday(): Flow<LocalDate> = merge(periodicChecks(), recheck)
        .map { today() }
        .distinctUntilChanged()

    override fun recheckToday() {
        recheck.tryEmit(Unit)
    }

    private fun periodicChecks(): Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(RECHECK_INTERVAL)
        }
    }

    private companion object {
        val RECHECK_INTERVAL = 1.minutes
    }
}
