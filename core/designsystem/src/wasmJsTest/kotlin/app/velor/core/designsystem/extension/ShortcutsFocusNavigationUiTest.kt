package app.velor.core.designsystem.extension

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.SinglePaneSceneStrategy
import androidx.navigation3.ui.NavDisplay
import app.velor.core.designsystem.component.navigation.NavBarItem
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_nav_ledger
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import kotlin.test.Test
import kotlin.test.assertEquals

private const val LAUNCH = "launch"
private const val TRANSITION_MILLIS = 300
private const val MAX_FOCUS_CHANGES = 50

private enum class Destination { Shell, FullScreen }

@OptIn(ExperimentalTestApi::class)
class ShortcutsFocusNavigationUiTest {
    private val calls = mutableListOf<String>()
    private val backStack = mutableStateListOf(Destination.Shell)
    private var focusChanges = 0

    @Test
    fun theShellAnswersAgainWhenAFullScreenWithTheShortcutCloses() = phoneUiTest {
        setThemedContent { Navigation() }
        awaitNode(hasTestTag(Destination.Shell.name))
        press(Key.DirectionLeft)
        press(Key.N)
        assertEquals(listOf(Destination.Shell.name, LAUNCH), calls)

        calls.clear()
        backStack.add(Destination.FullScreen)
        awaitNode(hasTestTag(Destination.FullScreen.name))
        press(Key.DirectionLeft)
        assertEquals(listOf(Destination.FullScreen.name), calls)

        calls.clear()
        backStack.removeAt(backStack.lastIndex)
        waitForIdle()
        onNode(hasTestTag(Destination.FullScreen.name)).assertDoesNotExist()
        press(Key.DirectionLeft)
        press(Key.N)
        assertEquals(listOf(Destination.Shell.name, LAUNCH), calls)
    }

    @Composable
    private fun Navigation() {
        NavDisplay(
            backStack = backStack,
            sceneStrategies = listOf(SinglePaneSceneStrategy()),
            transitionSpec = { fade() },
            popTransitionSpec = { fade() },
        ) { destination ->
            NavEntry(destination) {
                when (it) {
                    Destination.Shell -> Shell()
                    Destination.FullScreen -> AppScaffold(Modifier.failsOnAFocusLoop()) { Screen(it) }
                }
            }
        }
    }

    @Composable
    private fun Shell() {
        AppScaffold(
            modifier = Modifier
                .failsOnAFocusLoop()
                .keyboardShortcuts(mapOf(Key.N to { calls += LAUNCH }))
                .holdShortcutsFocus(),
            destinations = listOf(NavBarItem(Res.drawable.ic_nav_ledger, "ledger", selected = true) {}),
        ) { Screen(Destination.Shell) }
    }

    @Composable
    private fun Screen(destination: Destination) {
        SideArrowShortcutsEffect(onPrevious = { calls += destination.name }, onNext = {})
        Box(Modifier.testTag(destination.name).size(200.dp))
    }

    private fun Modifier.failsOnAFocusLoop() = onFocusChanged {
        check(++focusChanges < MAX_FOCUS_CHANGES) { "The two screens keep taking the focus from each other" }
    }

    private fun fade(): ContentTransform =
        fadeIn(tween(TRANSITION_MILLIS)) togetherWith fadeOut(tween(TRANSITION_MILLIS))

    private fun SkikoComposeUiTest.press(key: Key) {
        waitForIdle()
        onNode(isRoot()).performKeyInput { pressKey(key) }
        waitForIdle()
    }
}
