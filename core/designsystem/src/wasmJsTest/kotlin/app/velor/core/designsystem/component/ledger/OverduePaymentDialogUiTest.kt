package app.velor.core.designsystem.component.ledger

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.day_today
import app.velor.core.designsystem.resources.month_short_12
import app.velor.core.designsystem.resources.month_short_in_text
import app.velor.core.designsystem.resources.overdue_payment_on_date
import app.velor.core.domain.finance.usecase.OverduePayment
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class OverduePaymentDialogUiTest {

    private val overdue = LedgerEntry(
        id = "1", kind = LedgerEntryKind.Expense, sigla = "MO", description = "Energia",
        categoryName = "Moradia", accountName = "Inter", counterAccountName = null,
        amountCents = -14_235, signed = true, date = LocalDate(2026, 12, 10),
        status = LedgerEntryStatus.Overdue, installmentNumber = null, installmentCount = null,
        monthly = false, outOfCalc = false, canPay = true, simple = true, showAccount = true,
    )
    private var entry by mutableStateOf<LedgerEntry?>(overdue)
    private var today by mutableStateOf<LocalDate?>(LocalDate(2026, 12, 18))
    private val confirmed = mutableListOf<OverduePayment>()

    @Test
    fun theDateButtonConfirmsThePaymentOnItsDate() = phoneUiTest {
        show()
        val month = getString(Res.string.month_short_12)
        val date = "10 ${getString(Res.string.month_short_in_text, month.lowercase(), month)}"
        val onDate = hasText(getString(Res.string.overdue_payment_on_date, date))
        awaitNode(onDate)

        onNode(onDate).performClick()

        assertEquals(listOf(OverduePayment.ON_ITS_DATE), confirmed)
    }

    @Test
    fun theTodayButtonConfirmsThePaymentToday() = phoneUiTest {
        show()
        val todayButton = hasText(getString(Res.string.day_today))
        awaitNode(todayButton)

        onNode(todayButton).performClick()

        assertEquals(listOf(OverduePayment.TODAY), confirmed)
    }

    @Test
    fun showsNothingWithoutAnEntry() = phoneUiTest { assertClosesWhen { entry = null } }

    @Test
    fun showsNothingWithoutToday() = phoneUiTest { assertClosesWhen { today = null } }

    private suspend fun SkikoComposeUiTest.assertClosesWhen(change: () -> Unit) {
        show()
        val todayButton = hasText(getString(Res.string.day_today))
        awaitNode(todayButton)

        change()
        waitForIdle()

        onAllNodes(todayButton).assertCountEquals(0)
    }

    private suspend fun SkikoComposeUiTest.show() = setThemedContent {
        OverduePaymentDialog(entry = entry, today = today, onConfirm = { confirmed += it }, onDismiss = { })
    }
}
