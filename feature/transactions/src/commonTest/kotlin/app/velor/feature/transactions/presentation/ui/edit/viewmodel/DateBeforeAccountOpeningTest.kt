package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import app.velor.core.domain.finance.model.TransactionType
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DateBeforeAccountOpeningTest {

    private val opened = LocalDate(2026, 12, 10)
    private val older = LocalDate(2026, 1, 5)
    private val accounts = listOf(
        AccountOption(id = "new", name = "New", sigla = "NW", archived = false, openingDate = opened),
        AccountOption(id = "old", name = "Old", sigla = "OL", archived = false, openingDate = older),
        AccountOption(id = "unknown", name = "Unknown", sigla = "UN", archived = false),
    )

    private fun state(
        date: LocalDate?,
        accountId: String = "new",
        isNew: Boolean = true,
        initial: EntryForm = EntryForm(),
        type: TransactionType = TransactionType.EXPENSE,
        counterAccountId: String? = null,
    ) = TransactionEditUiState(
        isNew = isNew,
        accounts = accounts,
        form = EntryForm(type = type, date = date, accountId = accountId, counterAccountId = counterAccountId),
        initialForm = initial,
    )

    @Test
    fun `GIVEN a date before the account was opened WHEN the form is shown THEN the opening date is reported`() {
        assertEquals(opened, state(date = LocalDate(2026, 12, 1)).dateBeforeAccountOpening)
    }

    @Test
    fun `GIVEN the warning is shown WHEN the date is corrected THEN it goes away`() {
        assertNull(state(date = opened).dateBeforeAccountOpening)
        assertNull(state(date = LocalDate(2026, 12, 20)).dateBeforeAccountOpening)
    }

    @Test
    fun `GIVEN the warning is shown WHEN the account is swapped for an older one THEN it goes away`() {
        val date = LocalDate(2026, 12, 1)
        assertEquals(opened, state(date = date, accountId = "new").dateBeforeAccountOpening)
        assertNull(state(date = date, accountId = "old").dateBeforeAccountOpening)
        assertNull(state(date = date, accountId = "unknown").dateBeforeAccountOpening)
    }

    @Test
    fun `GIVEN no date yet WHEN the form is shown THEN there is no warning`() {
        assertNull(state(date = null).dateBeforeAccountOpening)
    }

    @Test
    fun `GIVEN a stored entry WHEN date and account are untouched THEN there is no warning`() {
        val date = LocalDate(2026, 12, 1)
        val initial = EntryForm(date = date, accountId = "new")
        assertNull(state(date = date, isNew = false, initial = initial).dateBeforeAccountOpening)
    }

    @Test
    fun `GIVEN a stored entry WHEN its date moves before the opening THEN the warning appears`() {
        val initial = EntryForm(date = LocalDate(2026, 12, 20), accountId = "new")
        assertEquals(
            opened,
            state(date = LocalDate(2026, 12, 1), isNew = false, initial = initial).dateBeforeAccountOpening,
        )
    }

    @Test
    fun `GIVEN a stored entry with an old date WHEN it moves to a newer account THEN the warning appears`() {
        val date = LocalDate(2026, 12, 1)
        val initial = EntryForm(date = date, accountId = "old")
        val edited = state(date = date, accountId = "new", isNew = false, initial = initial)
        assertEquals(opened, edited.dateBeforeAccountOpening)
    }

    @Test
    fun `GIVEN a transfer WHEN the destination account was opened later THEN the warning uses its opening date`() {
        val date = LocalDate(2026, 6, 1)
        assertEquals(
            opened,
            state(
                date = date,
                accountId = "old",
                type = TransactionType.TRANSFER,
                counterAccountId = "new",
            ).dateBeforeAccountOpening,
        )
    }

    @Test
    fun `GIVEN a balance adjustment WHEN the date is before the opening THEN there is no warning`() {
        assertNull(state(date = LocalDate(2026, 12, 1), type = TransactionType.ADJUSTMENT).dateBeforeAccountOpening)
    }
}
