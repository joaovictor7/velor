package app.velor.core.testing.finance

import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.time.Instant

/** Clock fixed on [today] and [now]; tests move it by assigning to the properties. */
class FakeFinanceClock(
    var today: LocalDate = LocalDate(2026, 6, 15),
    var now: Instant = Instant.fromEpochSeconds(1_700_000_000),
) : FinanceClock {
    override fun today() = today

    override fun now() = now
}

/** Ids `id-1`, `id-2`, ... in the order they are asked for. */
class SequentialIdGenerator : IdGenerator {
    private var counter = 0

    override fun newId() = "id-${++counter}"

    override fun categoryId(systemKey: String) = "category-$systemKey"

    override fun occurrenceId(seriesId: String, month: YearMonth) = "$seriesId@$month"
}
