package app.velor.feature.insights.presentation.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.domain.finance.rule.DateRange
import app.velor.core.domain.finance.rule.InsightsFilter
import app.velor.core.domain.finance.rule.InsightsPeriod
import app.velor.core.domain.finance.rule.Variation
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import app.velor.feature.insights.TEST_TODAY
import app.velor.feature.insights.presentation.ui.insights.InsightsScreen
import app.velor.feature.insights.presentation.ui.insights.viewmodel.InsightsAccount
import app.velor.feature.insights.presentation.ui.insights.viewmodel.InsightsData
import app.velor.feature.insights.presentation.ui.insights.viewmodel.InsightsEmpty
import app.velor.feature.insights.presentation.ui.insights.viewmodel.InsightsIntent
import app.velor.feature.insights.presentation.ui.insights.viewmodel.InsightsStatus
import app.velor.feature.insights.presentation.ui.insights.viewmodel.InsightsTab
import app.velor.feature.insights.presentation.ui.insights.viewmodel.InsightsUiState
import app.velor.feature.insights.presentation.ui.insights.viewmodel.RankedCategory
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.YearMonth
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals

private const val CATEGORIES = 30
private const val FIRST_CATEGORY = "category-10"
private const val LAST_CATEGORY = "category-39"
private const val SWIPE = 150f
private const val STEPS = 5
private const val SETTLE_MILLIS = 1_000L

private val pastMonth = InsightsFilter(month = YearMonth(2026, 3))

@OptIn(ExperimentalTestApi::class)
class InsightsScreenUiTest {
    private val calls = mutableListOf<InsightsIntent>()
    private var state by mutableStateOf(stateOf(pastMonth))

    @Test
    fun theGestureAndTheArrowsAskForTheMonth() = phoneUiTest {
        show()

        swipe(SWIPE)
        swipe(-SWIPE)
        press(Key.DirectionLeft)
        press(Key.DirectionRight)

        assertEquals(
            listOf<InsightsIntent>(
                InsightsIntent.PreviousMonth,
                InsightsIntent.NextMonth,
                InsightsIntent.PreviousMonth,
                InsightsIntent.NextMonth,
            ),
            calls,
        )
    }

    @Test
    fun theCurrentMonthHasNoNext() = phoneUiTest {
        state = stateOf(InsightsFilter())
        show()

        swipe(-SWIPE)
        press(Key.DirectionRight)

        assertEquals(emptyList(), calls)
    }

    @Test
    fun theFlowTabDoesNotMoveByMonth() = phoneUiTest {
        state = stateOf(pastMonth).copy(tab = InsightsTab.Flow)
        show(ready = false)

        swipeAndPressBothWays()

        assertEquals(emptyList(), calls)
    }

    @Test
    fun aPeriodThatIsNotAMonthDoesNotMove() = phoneUiTest {
        state = stateOf(InsightsFilter(period = InsightsPeriod.THIS_YEAR))
        show()

        swipeAndPressBothWays()

        assertEquals(emptyList(), calls)
    }

    @Test
    fun anotherMonthScrollsBackToTheTop() = phoneUiTest {
        show()
        scrollToTheEnd()

        state = stateOf(InsightsFilter(month = YearMonth(2026, 2)))
        waitForIdle()

        onNodeWithText(FIRST_CATEGORY, substring = true).assertIsDisplayed()
    }

    @Test
    fun otherAccountsOrPendingEntriesKeepTheScroll() = phoneUiTest {
        show()
        scrollToTheEnd()

        state = stateOf(pastMonth.copy(accountIds = setOf("a")))
        waitForIdle()
        onNodeWithText(FIRST_CATEGORY, substring = true).assertIsNotDisplayed()

        state = stateOf(pastMonth.copy(accountIds = setOf("a"), includePending = true))
        waitForIdle()
        onNodeWithText(FIRST_CATEGORY, substring = true).assertIsNotDisplayed()
    }

    private suspend fun SkikoComposeUiTest.show(ready: Boolean = true) {
        setThemedContent {
            AppScaffold {
                InsightsScreen(uiState = state, onExecuteIntent = { if (it is InsightsIntent) record(it) })
            }
        }
        awaitNode(if (ready) hasText(FIRST_CATEGORY, substring = true) else hasClickAction())
    }

    private fun record(intent: InsightsIntent) {
        val months = when (intent) {
            InsightsIntent.PreviousMonth -> -1
            InsightsIntent.NextMonth -> 1
            else -> return
        }
        calls += intent
        val shown = state.filter.month ?: return
        state = stateOf(state.filter.copy(month = shown.plus(months, DateTimeUnit.MONTH)))
    }

    private fun SkikoComposeUiTest.scrollToTheEnd() {
        onNodeWithText(LAST_CATEGORY, substring = true).performScrollTo()
        waitForIdle()
        onNodeWithText(FIRST_CATEGORY, substring = true).assertIsNotDisplayed()
    }

    private fun SkikoComposeUiTest.swipeAndPressBothWays() {
        swipe(SWIPE)
        swipe(-SWIPE)
        press(Key.DirectionLeft)
        press(Key.DirectionRight)
    }

    private fun SkikoComposeUiTest.swipe(distance: Float) {
        waitForIdle()
        onNode(isRoot()).performTouchInput {
            down(center)
            repeat(STEPS) { moveBy(Offset(distance / STEPS, 0f)) }
            up()
        }
        mainClock.advanceTimeBy(SETTLE_MILLIS)
        waitForIdle()
    }

    private fun SkikoComposeUiTest.press(key: Key) {
        waitForIdle()
        onNode(isRoot()).performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun stateOf(filter: InsightsFilter): InsightsUiState {
        val range = DateRange(TEST_TODAY, TEST_TODAY)
        val data = InsightsData(
            today = TEST_TODAY,
            range = range,
            previousRange = range,
            totalCents = 3_000L,
            previousTotalCents = 0L,
            afterTodayCents = 0L,
            variation = Variation.None,
            empty = InsightsEmpty.None,
            ranking = List(CATEGORIES) {
                val name = "category-${it + 10}"
                RankedCategory(name, name, 100L, 3, 0.03f, Variation.None)
            },
            rise = null,
            drop = null,
            flow = emptyList(),
            flowEmpty = true,
            accounts = listOf(InsightsAccount("a", "CA", "Account a")),
            filter = filter,
        )
        return InsightsUiState(status = InsightsStatus.Ready, filter = filter, data = data)
    }
}
