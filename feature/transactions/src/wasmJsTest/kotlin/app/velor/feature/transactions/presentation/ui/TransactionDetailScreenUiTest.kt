package app.velor.feature.transactions.presentation.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.designsystem.component.ledger.LedgerEntryKind
import app.velor.core.designsystem.component.ledger.LedgerEntryStatus
import app.velor.core.designsystem.component.toast.ToastState
import app.velor.core.designsystem.composition.LocalToastState
import app.velor.core.designsystem.resources.bottom_sheet_close
import app.velor.core.testing.ui.assertWhole
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import app.velor.core.ui.interfaces.Intent
import app.velor.feature.transactions.presentation.ui.detail.TransactionDetailScreen
import app.velor.feature.transactions.presentation.ui.detail.viewmodel.DetailStatus
import app.velor.feature.transactions.presentation.ui.detail.viewmodel.TransactionDetailIntent
import app.velor.feature.transactions.presentation.ui.detail.viewmodel.TransactionDetailIntentReceiver
import app.velor.feature.transactions.presentation.ui.detail.viewmodel.TransactionDetailUiState
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.detail_account
import app.velor.feature.transactions.resources.detail_date
import app.velor.feature.transactions.resources.detail_delete
import app.velor.feature.transactions.resources.detail_duplicate
import app.velor.feature.transactions.resources.detail_edit
import app.velor.feature.transactions.resources.detail_repetition
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import app.velor.core.designsystem.resources.Res as DesignSystemRes

private const val TOAST = "A message long enough for the toast to reach across the sheet and over delete"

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
    fun tappingCloseCallsBackOnce() = phoneUiTest {
        show(state)

        close().performTouchInput { click() }
        waitForIdle()

        assertEquals(1, backs)
    }

    @Test
    fun aBusySheetDoesNotClose() = phoneUiTest {
        show(state.copy(busy = true))

        close().performTouchInput { click() }
        waitForIdle()

        assertEquals(0, backs)
    }

    @Test
    fun aBusySheetIgnoresBack() = phoneUiTest {
        var busy by mutableStateOf(true)
        var dispatcher: NavigationEventDispatcher? = null
        val input = DirectNavigationEventInput()
        setThemedContent {
            dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher
            TransactionDetailScreen(uiState = state.copy(busy = busy), onBack = { backs++ })
        }
        awaitNode(hasContentDescription(getString(DesignSystemRes.string.bottom_sheet_close)))
        runOnIdle {
            dispatcher?.addInput(input)
            input.backCompleted()
        }
        waitForIdle()
        assertEquals(0, backs)

        busy = false
        waitForIdle()
        runOnIdle { input.backCompleted() }
        waitForIdle()

        assertEquals(1, backs)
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
        onNodeWithText(delete).performTouchInput { click() }
        waitForIdle()
        assertTrue(TransactionDetailIntent.Delete in intents, "$intents")
        intents.clear()

        runOnIdle { toasts.show(TOAST) }
        awaitNode(hasText(TOAST))

        val toast = onNodeWithText(TOAST).fetchSemanticsNode().boundsInRoot
        val shared = toast.intersect(button)
        assertTrue(shared.width > 0f && shared.height > 0f, "$toast $button")
        onNodeWithText(TOAST).performTouchInput { click(shared.center - toast.topLeft) }
        waitForIdle()
        assertTrue(TransactionDetailIntent.Delete !in intents, "$intents")
        assertNull(toasts.current)
    }

    @Test
    fun theThreeActionsShareARowWithTheirWholeText() = assertActionsInOneRow(fontScale = 1f)

    @Test
    fun theThreeActionsShareARowWithLargeText() = assertActionsInOneRow(fontScale = 1.5f)

    private fun assertActionsInOneRow(fontScale: Float) = phoneUiTest(fontScale = fontScale) {
        show(state)
        val labels = listOf(Res.string.detail_edit, Res.string.detail_duplicate, Res.string.detail_delete)
            .map { getString(it) }
        labels.forEach { awaitNode(hasText(it)) }

        val buttons = labels.map { onNodeWithText(it).fetchSemanticsNode().boundsInRoot }

        assertEquals(1, buttons.map { it.top to it.bottom }.distinct().size, "$buttons")
        labels.forEach {
            onNodeWithText(it).assertWhole()
            onNodeWithText(it, useUnmergedTree = true).assertWhole()
        }
    }

    @Test
    fun theHiddenLabelsAreRead() = phoneUiTest {
        show(state)

        listOf(Res.string.detail_date, Res.string.detail_account, Res.string.detail_repetition).forEach {
            awaitNode(hasContentDescription("${getString(it)}, ", substring = true))
        }
    }

    private suspend fun SkikoComposeUiTest.show(uiState: TransactionDetailUiState) {
        setThemedContent {
            TransactionDetailScreen(uiState = uiState, onExecuteIntent = { intents += it }, onBack = { backs++ })
        }
        awaitNode(hasContentDescription(getString(DesignSystemRes.string.bottom_sheet_close)))
    }

    private suspend fun SkikoComposeUiTest.close() =
        onNodeWithContentDescription(getString(DesignSystemRes.string.bottom_sheet_close))
}
