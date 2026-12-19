package app.velor.core.domain.finance.provider

import kotlinx.datetime.YearMonth

interface IdGenerator {

    /** A new UUIDv7 as text. */
    fun newId(): String

    /** Same id on every device for the same [systemKey], so no device creates a default category twice. */
    fun categoryId(systemKey: String): String

    /** Same id on every device for the same series and month, so two devices never create the same occurrence twice. */
    fun occurrenceId(seriesId: String, month: YearMonth): String
}
