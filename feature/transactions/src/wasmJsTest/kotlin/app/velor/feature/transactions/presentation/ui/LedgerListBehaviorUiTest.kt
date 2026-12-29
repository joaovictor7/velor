package app.velor.feature.transactions.presentation.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.designsystem.component.ledger.LedgerEntryKind
import app.velor.core.designsystem.component.ledger.LedgerEntryStatus
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import app.velor.feature.transactions.presentation.ui.ledger.LedgerScreen
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerIntent
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerListItem
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerStatus
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerUiState
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.ScrollRequest
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.ScrollTarget
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.testLedgerContent
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.ledger_upcoming
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.designsystem.resources.ledger_entry_mark_paid
import app.velor.core.designsystem.resources.ledger_today_down
import app.velor.core.designsystem.resources.ledger_today_go
import app.velor.core.designsystem.resources.ledger_today_up

private const val ENTRIES = 30
private const val PANE_WIDTH = 800
private val TODAY = LocalDate(2026, 3, 18)

@OptIn(ExperimentalTestApi::class)
class LedgerListBehaviorUiTest {
    private val calls = mutableListOf<String>()

    private fun entry(id: String, payable: Boolean = false) = LedgerEntry(
        id = id, kind = LedgerEntryKind.Expense, sigla = "ME", description = "Entry $id",
        categoryName = "Casa", accountName = "Carteira", counterAccountName = null,
        amountCents = -1_000, signed = true, date = TODAY,
        status = if (payable) LedgerEntryStatus.Pending else LedgerEntryStatus.Settled,
        installmentNumber = null, installmentCount = null,
        monthly = false, outOfCalc = false, canPay = payable, simple = true, showAccount = true,
    )

    private fun rows(prefix: String, count: Int = ENTRIES) =
        (1..count).map { LedgerListItem.Entry(entry("$prefix$it")) }

    private val todayHeader =
        LedgerListItem.DayHeader(TODAY, today = true, totalCents = null, balanceCents = 12_345)

    private val olderHeader = LedgerListItem.DayHeader(LocalDate(2026, 3, 5), today = false, totalCents = -55_555)

    private val laterHeader = LedgerListItem.DayHeader(LocalDate(2026, 3, 25), today = false, totalCents = -44_444)

    private val mixed = listOf(
        LedgerListItem.FutureHeader(count = 2, totalCents = -98_765, expanded = false),
        todayHeader,
        LedgerListItem.Entry(entry("plain", payable = true)),
        LedgerListItem.GroupHeader(purchaseMonth = YearMonth(2026, 2), totalCents = -77_777),
        LedgerListItem.GroupEntry(entry("group"), endsSection = true),
    )

    private fun state(items: List<LedgerListItem>, selectedId: String? = null) = LedgerUiState(
        status = LedgerStatus.Ready,
        month = YearMonth(2026, 3),
        selectedId = selectedId,
        scrollHandled = 1,
        content = testLedgerContent(items = items),
    )

    @Test
    fun theWideTableShowsEveryKindOfRow() = wideUiTest {
        show({ state(mixed) }, WindowWidthClass.Expanded)

        listOf("123,45", "Entry plain", "Entry group", "777,77", "987,65").forEach {
            onNodeWithText(it, substring = true).assertIsDisplayed()
        }
        onNodeWithText(getString(Res.string.ledger_upcoming), substring = true, ignoreCase = true).assertIsDisplayed()
    }

    @Test
    fun aRowOfTheWideTableSelectsTheEntryAndPaysIt() = wideUiTest {
        show({ state(mixed) }, WindowWidthClass.Expanded)

        click("Entry plain")
        click("Entry group")
        pay()

        assertEquals(
            listOf(
                LedgerIntent.SelectEntry("plain"),
                LedgerIntent.SelectEntry("group"),
                LedgerIntent.PayEntry("plain"),
            ).map { it.toString() },
            calls,
        )
    }

    @Test
    fun aRowOfTheCompactListOpensTheEntryAndPaysIt() = phoneUiTest {
        show({ state(mixed) }, WindowWidthClass.Compact)

        click("Entry plain")
        pay()

        assertEquals(listOf(LedgerIntent.OpenEntry("plain"), LedgerIntent.PayEntry("plain")).map { it.toString() }, calls)
    }

    @Test
    fun theTodayPillIsOnlyThereWhileTodayIsAboveTheWindow() = phoneUiTest {
        val items = listOf(todayHeader) + rows("today", 2) + olderHeader + rows("old")
        show({ state(items) }, WindowWidthClass.Compact)
        val go = getString(DesignSystemRes.string.ledger_today_go)
        onNodeWithContentDescription(go).assertDoesNotExist()

        onNode(hasScrollToIndexAction()).performScrollToIndex(ENTRIES)
        awaitNode(hasText(getString(DesignSystemRes.string.ledger_today_up)))
        onNodeWithContentDescription(go).performClick()
        waitForIdle()

        onNodeWithText("123,45", substring = true).assertIsDisplayed()
        onNodeWithContentDescription(go).assertDoesNotExist()
    }

    @Test
    fun theTodayPillPointsDownAndScrollsToTodayBelowTheWindow() = phoneUiTest {
        val items = listOf(laterHeader) + rows("later") + todayHeader + rows("today")
        show({ state(items) }, WindowWidthClass.Compact)
        val go = getString(DesignSystemRes.string.ledger_today_go)
        awaitNode(hasText(getString(DesignSystemRes.string.ledger_today_down)))
        onNodeWithText("123,45", substring = true).assertDoesNotExist()

        onNodeWithContentDescription(go).performClick()
        waitForIdle()

        onNodeWithText("123,45", substring = true).assertIsDisplayed()
        onNodeWithContentDescription(go).assertDoesNotExist()
    }

    @Test
    fun theChosenRowStaysInSightWhenTheSidePaneTurnsTheTableIntoTheList() = wideUiTest {
        val items = listOf(olderHeader) + rows("e")
        var state by mutableStateOf(state(items))
        show({ state }, WindowWidthClass.Expanded)
        val lastInTable = (1..ENTRIES).last { isShown("Entry e$it") }
        val chosen = "Entry e$lastInTable"

        state = state.copy(selectedId = "e1")
        waitForIdle()
        assertTrue(!isShown(chosen), "the list is not taller than the table")

        state = state.copy(selectedId = null)
        waitForIdle()
        onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        waitForIdle()
        state = state.copy(selectedId = "e$lastInTable")
        waitForIdle()

        onNodeWithText(chosen).assertIsDisplayed()
    }

    @Test
    fun aNewScrollRequestScrollsToItsTargetAndIsReported() = phoneUiTest {
        show({ scrolling(handled = 1) }, WindowWidthClass.Compact)

        onNodeWithText("555,55", substring = true).assertIsDisplayed()
        assertEquals(listOf(LedgerIntent.ScrollHandled(2).toString()), initialCalls)
    }

    @Test
    fun aScrollRequestAlreadyHandledDoesNotScroll() = phoneUiTest {
        show({ scrolling(handled = 2) }, WindowWidthClass.Compact)

        onNodeWithText("123,45", substring = true).assertIsDisplayed()
        onNodeWithText("555,55", substring = true).assertDoesNotExist()
        assertEquals(emptyList(), initialCalls)
    }

    private fun scrolling(handled: Int): LedgerUiState {
        val items = listOf(todayHeader) + rows("today") + olderHeader + rows("old")
        val base = state(items)
        val request = ScrollRequest(2, ScrollTarget.Day(LocalDate(2026, 3, 5)))
        return base.copy(scrollHandled = handled, content = testLedgerContent(items = items).copy(scroll = request))
    }

    private var initialCalls = emptyList<String>()

    private fun wideUiTest(block: suspend SkikoComposeUiTest.() -> Unit) =
        runSkikoComposeUiTest(size = Size(1200f, 1000f), density = Density(1f), block = block)

    private suspend fun SkikoComposeUiTest.show(state: () -> LedgerUiState, widthClass: WindowWidthClass) {
        setThemedContent {
            CompositionLocalProvider(LocalWindowWidthClass provides widthClass) {
                LedgerScreen(
                    uiState = state(),
                    onExecuteIntent = { calls += it.toString() },
                    detail = { _, _ -> Box(Modifier.width(PANE_WIDTH.dp).fillMaxHeight()) },
                )
            }
        }
        awaitNode(hasScrollToIndexAction())
        awaitNode(hasText("Entry ", substring = true))
        waitForIdle()
        initialCalls = calls.toList()
        calls.clear()
    }

    private fun SkikoComposeUiTest.isShown(text: String) =
        onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() && onNodeWithText(text).isDisplayed()

    private fun SkikoComposeUiTest.click(text: String) {
        onNodeWithText(text).performClick()
        waitForIdle()
    }

    private suspend fun SkikoComposeUiTest.pay() {
        val description = hasContentDescription(getString(DesignSystemRes.string.ledger_entry_mark_paid, "Entry plain"))
        awaitNode(description)
        onNode(description).performClick()
        waitForIdle()
    }
}
