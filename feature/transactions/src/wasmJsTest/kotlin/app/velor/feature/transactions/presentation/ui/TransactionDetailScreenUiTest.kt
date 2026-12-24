package app.velor.feature.transactions.presentation.ui

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.setThemedContent
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.designsystem.component.ledger.LedgerEntryKind
import app.velor.core.designsystem.component.ledger.LedgerEntryStatus
import app.velor.core.designsystem.component.toast.ToastState
import app.velor.core.designsystem.composition.LocalToastState
import app.velor.core.designsystem.resources.bottom_sheet_close
import app.velor.core.router.navkey.transactions.LedgerNavKey
import app.velor.core.router.navkey.transactions.TransactionDetailNavKey
import app.velor.core.ui.interfaces.Intent
import app.velor.feature.transactions.navigation.closeDetail
import app.velor.feature.transactions.presentation.ui.detail.TransactionDetailScreen
import app.velor.feature.transactions.presentation.ui.detail.viewmodel.DetailStatus
import app.velor.feature.transactions.presentation.ui.detail.viewmodel.TransactionDetailIntent
import app.velor.feature.transactions.presentation.ui.detail.viewmodel.TransactionDetailIntentReceiver
import app.velor.feature.transactions.presentation.ui.detail.viewmodel.TransactionDetailUiState
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.detail_account
import app.velor.feature.transactions.resources.detail_date
import app.velor.feature.transactions.resources.detail_delete
import app.velor.feature.transactions.resources.detail_repetition
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import app.velor.core.designsystem.resources.Res as DesignSystemRes

private const val TOAST = "toast-on-the-sheet"

@OptIn(ExperimentalTestApi::class)
class TransactionDetailScreenUiTest {
    private val intents = mutableListOf<Intent<TransactionDetailIntentReceiver>>()
    private var backs = 0

    private val entry = LedgerEntry(
        id = "1", kind = LedgerEntryKind.Expense, sigla = "ME", description = "Mercado",
        categoryName = "Casa", accountName = "Carteira", counterAccountName = null,
        amountCents = -1_000, signed = true, date = LocalDate(2026, 12, 18),
        status = LedgerEntryStatus.Pending, installmentNumber = null, installmentCount = null,
        monthly = true, outOfCalc = false, canPay = true, simple = true, showAccount = true,
    )
    private val state = TransactionDetailUiState(status = DetailStatus.Ready, entry = entry)

    @Test
    fun closingTwiceLeavesTheScreenBelow() = phoneUiTest {
        val detail = TransactionDetailNavKey("1")
        val stack = NavBackStack<NavKey>(LedgerNavKey(), LedgerNavKey(), detail)
        show(state) {
            backs++
            stack.closeDetail(detail)
        }

        close().performTouchInput { doubleClick() }
        waitForIdle()

        assertEquals(2, backs)
        assertEquals(2, stack.size)
    }

    @Test
    fun aBusySheetDoesNotClose() = phoneUiTest {
        show(state.copy(busy = true))

        close().performTouchInput { click() }
        waitForIdle()

        assertEquals(0, backs)
    }

    @Test
    fun aToastShowsInsideTheSheetAndKeepsTheTapFromDelete() = phoneUiTest {
        val toasts = ToastState()
        setThemedContent {
            CompositionLocalProvider(LocalToastState provides toasts) {
                TransactionDetailScreen(uiState = state, onExecuteIntent = { intents += it })
            }
        }
        val delete = getString(Res.string.detail_delete)
        awaitNode(hasText(delete))
        val button = onNodeWithText(delete).fetchSemanticsNode().boundsInRoot

        runOnIdle { toasts.show(TOAST) }
        awaitNode(hasText(TOAST))

        val toast = onNodeWithText(TOAST).fetchSemanticsNode().boundsInRoot
        val shared = toast.intersect(button)
        assertTrue(shared.width > 0f && shared.height > 0f, "$toast $button")
        onNodeWithText(TOAST).performTouchInput { click(shared.center - toast.topLeft) }
        waitForIdle()
        assertTrue(TransactionDetailIntent.Delete !in intents, "$intents")
    }

    @Test
    fun theHiddenLabelsAreRead() = phoneUiTest {
        show(state)

        listOf(Res.string.detail_date, Res.string.detail_account, Res.string.detail_repetition).forEach {
            awaitNode(hasContentDescription("${getString(it)}, ", substring = true))
        }
    }

    private suspend fun SkikoComposeUiTest.show(uiState: TransactionDetailUiState, onBack: () -> Unit = { backs++ }) {
        setThemedContent {
            TransactionDetailScreen(uiState = uiState, onExecuteIntent = { intents += it }, onBack = onBack)
        }
        awaitNode(hasContentDescription(getString(DesignSystemRes.string.bottom_sheet_close)))
    }

    private suspend fun SkikoComposeUiTest.close() =
        onNodeWithContentDescription(getString(DesignSystemRes.string.bottom_sheet_close))
}
