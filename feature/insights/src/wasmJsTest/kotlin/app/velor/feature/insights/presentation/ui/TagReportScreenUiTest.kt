package app.velor.feature.insights.presentation.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.designsystem.component.ledger.LedgerEntryKind
import app.velor.core.designsystem.component.ledger.LedgerEntryStatus
import app.velor.core.designsystem.composition.PrivacyProvider
import app.velor.core.domain.finance.model.CategoryIcon
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import app.velor.feature.insights.TEST_TODAY
import app.velor.feature.insights.presentation.ui.tag.TagReportScreen
import app.velor.feature.insights.presentation.ui.tag.viewmodel.TagCategoryShare
import app.velor.feature.insights.presentation.ui.tag.viewmodel.TagCurrencyBlock
import app.velor.feature.insights.presentation.ui.tag.viewmodel.TagReportStatus
import app.velor.feature.insights.presentation.ui.tag.viewmodel.TagReportUiState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val CATEGORY = "Hospedagem"

@OptIn(ExperimentalTestApi::class)
class TagReportScreenUiTest {
    private val state = TagReportUiState(
        status = TagReportStatus.Ready,
        name = "Viagem",
        today = TEST_TODAY,
        currencies = listOf(
            TagCurrencyBlock(
                currencyCode = "BRL",
                spentCents = 98_765,
                incomeCents = 0,
                toPayCents = 43_210,
                toReceiveCents = 0,
                splitType = TransactionType.EXPENSE,
                categories = listOf(TagCategoryShare(CATEGORY, CategoryIcon.TAG, 98_765, 100, 1f)),
            ),
        ),
        entries = listOf(
            LedgerEntry(
                id = "e1",
                kind = LedgerEntryKind.Expense,
                sigla = "HO",
                description = "hotel",
                categoryName = CATEGORY,
                accountName = "Conta",
                counterAccountName = null,
                amountCents = -98_765,
                signed = true,
                date = TEST_TODAY,
                status = LedgerEntryStatus.Settled,
                installmentNumber = null,
                installmentCount = null,
                monthly = false,
                outOfCalc = false,
                canPay = false,
                simple = true,
                showAccount = true,
            ),
        ),
    )

    @Test
    fun theAmountsAndThePercentagesShow() = phoneUiTest {
        show(hidden = false)

        assertTrue(count("987,65") > 0)
        assertTrue(count("432,10") > 0)
        assertTrue(count("100%") > 0)
    }

    @Test
    fun theHiddenValuesLeaveNoAmountOrPercentage() = phoneUiTest {
        show(hidden = true)

        assertEquals(0, count("987,65") + count("987.65"))
        assertEquals(0, count("432,10") + count("432.10"))
        assertEquals(0, count("100%"))
    }

    private fun SkikoComposeUiTest.count(text: String) = onAllNodes(
        hasText(text, substring = true) or hasContentDescription(text, substring = true),
        useUnmergedTree = true,
    ).fetchSemanticsNodes().size

    private suspend fun SkikoComposeUiTest.show(hidden: Boolean) {
        setThemedContent { PrivacyProvider(hidden) { TagReportScreen(uiState = state) } }
        awaitNode(hasText("Viagem"))
    }
}
