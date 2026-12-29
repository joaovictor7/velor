package app.velor.feature.transactions.presentation.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.pressKey
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.composition.BackInterceptor
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.core.domain.finance.rule.StatementFilter
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import app.velor.feature.transactions.presentation.ui.ledger.LedgerScreen
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerIntent
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerStatus
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerUiState
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.testLedgerContent
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

private const val LEFT_SCREEN = "LeftScreen"

private val ready = LedgerUiState(
    status = LedgerStatus.Ready,
    month = YearMonth(2026, 3),
    content = testLedgerContent(),
)

@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class LedgerScreenKeysUiTest {
    private val calls = mutableListOf<String>()
    private val backInput = DirectNavigationEventInput()

    @Test
    fun theArrowsChangeTheMonth() = phoneUiTest {
        show(ready)

        press(Key.DirectionLeft)
        press(Key.DirectionRight)

        assertEquals(listOf(LedgerIntent.PreviousMonth.toString(), LedgerIntent.NextMonth.toString()), calls)
    }

    @Test
    fun theArrowsStayQuietInTheSearch() = phoneUiTest {
        show(ready.copy(searching = true))

        press(Key.DirectionLeft)
        press(Key.DirectionRight)

        assertEquals(emptyList(), calls)
    }

    @Test
    fun theArrowsStayQuietInTheEntriesToResolve() = phoneUiTest {
        show(ready.copy(filter = StatementFilter.TO_RESOLVE, content = testLedgerContent(monthWide = false)))

        press(Key.DirectionLeft)
        press(Key.DirectionRight)

        assertEquals(emptyList(), calls)
    }

    @Test
    fun anUnusedEscapeGoesBackToCloseTheChosenEntry() = phoneUiTest {
        show(ready.copy(selectedId = "entry"), widthClass = WindowWidthClass.Expanded)

        val consumed = onNode(isRoot()).performKeyPress(KeyEvent(Key.Escape, KeyEventType.KeyDown))
        waitForIdle()

        assertFalse(consumed)
        assertEquals(emptyList(), calls)

        goBack()

        assertEquals(listOf(LedgerIntent.CloseEntry("entry").toString()), calls)
    }

    @Test
    fun escapeOnAFullScreenClosesTheSearch() = phoneUiTest {
        show(ready.copy(searching = true), widthClass = WindowWidthClass.Expanded)

        press(Key.Escape)

        assertEquals(listOf(LedgerIntent.ToggleSearch.toString()), calls)
    }

    private suspend fun SkikoComposeUiTest.show(
        state: LedgerUiState,
        widthClass: WindowWidthClass = WindowWidthClass.Compact,
    ) {
        setThemedContent {
            val backOwner = rememberNavigationEventDispatcherOwner(parent = null)
            DisposableEffect(backOwner) {
                backOwner.navigationEventDispatcher.addInput(backInput)
                onDispose { backOwner.navigationEventDispatcher.removeInput(backInput) }
            }
            CompositionLocalProvider(
                LocalWindowWidthClass provides widthClass,
                LocalNavigationEventDispatcherOwner provides backOwner,
            ) {
                BackInterceptor(enabled = true) { calls += LEFT_SCREEN }
                AppScaffold {
                    LedgerScreen(
                        uiState = state,
                        onExecuteIntent = { calls += it.toString() },
                        onBack = {},
                        closesSearchOnBack = true,
                    )
                }
            }
        }
        awaitNode(hasClickAction())
        waitForIdle()
        calls.clear()
    }

    private fun SkikoComposeUiTest.goBack() {
        runOnIdle { backInput.backCompleted() }
        waitForIdle()
    }

    private fun SkikoComposeUiTest.press(key: Key) {
        waitForIdle()
        onNode(isRoot()).performKeyInput { pressKey(key) }
        waitForIdle()
    }
}
