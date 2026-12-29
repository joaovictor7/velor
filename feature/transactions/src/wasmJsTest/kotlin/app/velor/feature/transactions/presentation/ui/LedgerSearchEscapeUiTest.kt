package app.velor.feature.transactions.presentation.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import app.velor.core.designsystem.composition.BackInterceptor
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.window.WindowWidthClass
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

private val field = SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText)
private const val LEFT_SCREEN = "LeftScreen"

@OptIn(ExperimentalTestApi::class)
class LedgerSearchEscapeUiTest {

    @Test
    fun escapeInTheSearchFieldClosesTheSearch() = phoneUiTest {
        assertEquals(listOf(LedgerIntent.ToggleSearch.toString()), afterEscape(selectedId = null))
    }

    @Test
    fun escapeInTheSearchFieldOfACompactWindowClosesTheSearch() = phoneUiTest {
        assertEquals(
            listOf(LedgerIntent.ToggleSearch.toString()),
            afterEscape(selectedId = null, widthClass = WindowWidthClass.Compact),
        )
    }

    @Test
    fun escapeClosesTheChosenEntryBeforeTheSearch() = phoneUiTest {
        assertEquals(listOf(LedgerIntent.CloseEntry("entry").toString()), afterEscape(selectedId = "entry"))
    }

    private suspend fun SkikoComposeUiTest.afterEscape(
        selectedId: String?,
        widthClass: WindowWidthClass = WindowWidthClass.Medium,
    ): List<String> {
        val calls = mutableListOf<String>()
        val state = LedgerUiState(
            status = LedgerStatus.Ready,
            month = YearMonth(2026, 3),
            searching = true,
            selectedId = selectedId,
            content = testLedgerContent(),
        )
        setThemedContent {
            CompositionLocalProvider(
                LocalWindowWidthClass provides widthClass,
                LocalNavigationEventDispatcherOwner provides rememberNavigationEventDispatcherOwner(parent = null),
            ) {
                BackInterceptor(enabled = true) { calls += LEFT_SCREEN }
                LedgerScreen(uiState = state, onExecuteIntent = { calls += it.toString() }, closesSearchOnBack = true)
            }
        }
        awaitNode(field)
        onNode(field).performClick()
        onNode(field).assertIsFocused()
        calls.clear()

        onNode(field).performKeyInput { pressKey(Key.Escape) }
        waitForIdle()

        return calls
    }
}
