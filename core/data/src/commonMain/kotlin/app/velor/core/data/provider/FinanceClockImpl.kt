package app.velor.core.data.provider

import app.velor.core.domain.finance.provider.FinanceClock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

internal class FinanceClockImpl : FinanceClock {

    override fun today(): LocalDate = now().toLocalDateTime(TimeZone.currentSystemDefault()).date

    override fun now(): Instant = Clock.System.now()
}
