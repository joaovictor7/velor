package app.velor.core.designsystem.component.navigation

import androidx.compose.ui.test.hasText
import app.velor.core.testing.ui.awaitNode
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import app.velor.core.designsystem.assertWhole
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.flow_expense
import app.velor.core.designsystem.resources.flow_income
import app.velor.core.designsystem.resources.nav_action_transfer
import app.velor.core.testing.ui.setThemedContent
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals

private const val LABEL = "open-menu"

@OptIn(ExperimentalTestApi::class)
class NavBarCenterButtonUiTest {
    private val calls = mutableListOf<FlowType>()
    private var dispatcher: NavigationEventDispatcher? = null

    @Test
    fun aSecondTapClosesTheMenu() = phoneUiTest {
        val transfer = show()
        openMenu(transfer)

        onNodeWithContentDescription(LABEL).performClick()

        assertClosed(transfer)
    }

    @Test
    fun aTapOutsideClosesTheMenu() = phoneUiTest {
        val transfer = show()
        openMenu(transfer)

        onAllNodes(isRoot())[0].performTouchInput { click(Offset(8f, 8f)) }

        assertClosed(transfer)
    }

    @Test
    fun backClosesTheMenu() = phoneUiTest {
        val transfer = show()
        openMenu(transfer)

        val input = DirectNavigationEventInput()
        runOnIdle {
            dispatcher?.addInput(input)
            input.backCompleted()
        }

        assertClosed(transfer)
    }

    @Test
    fun eachOptionCallsItsActionOnce() = phoneUiTest {
        val transfer = show()
        optionNames().forEachIndexed { index, (flow, name) ->
            openMenu(transfer)

            onNodeWithText(name).performClick()

            assertEquals(index + 1, calls.size)
            assertEquals(flow, calls.last())
            assertClosed(transfer)
        }
    }

    @Test
    fun theThreeOptionsAreWholeAtLargeText() = phoneUiTest(fontScale = 1.5f) {
        val transfer = show()
        val names = optionNames()
        openMenu(transfer)

        names.forEach { (_, name) ->
            onNodeWithText(name).assertWhole()
            onNodeWithText(name, useUnmergedTree = true).assertWhole()
        }
    }

    private suspend fun optionNames() = listOf(
        FlowType.Expense to getString(Res.string.flow_expense),
        FlowType.Income to getString(Res.string.flow_income),
        FlowType.Transfer to getString(Res.string.nav_action_transfer),
    )

    private suspend fun SkikoComposeUiTest.show(): String {
        val options = listOf(FlowType.Expense, FlowType.Income, FlowType.Transfer).map { flow ->
            NavActionOption(flow = flow) { calls += flow }
        }
        setThemedContent {
            dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                NavBarCenterButton(contentDescription = LABEL, options = options)
            }
        }
        return getString(Res.string.nav_action_transfer)
    }

    private suspend fun SkikoComposeUiTest.openMenu(transfer: String) {
        onNodeWithContentDescription(LABEL).performClick()
        awaitNode(hasText(transfer))
        onNodeWithText(transfer).assertWhole()
    }

    private fun SkikoComposeUiTest.assertClosed(transfer: String) {
        waitForIdle()
        assertEquals(0, onAllNodesWithText(transfer).fetchSemanticsNodes().size)
    }
}
