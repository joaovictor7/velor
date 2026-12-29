package app.velor.core.designsystem.extension

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.KeyInjectionScope
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.rememberLifecycleOwner
import app.velor.core.designsystem.component.textfield.TextField
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val PREVIOUS = "previous"
private const val NEXT = "next"
private const val SHORTCUT = "shortcut"
private const val HOLD_MILLIS = 2_000L

private val field = SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText)

@OptIn(ExperimentalTestApi::class)
class SideArrowShortcutsUiTest {
    private val calls = mutableListOf<String>()
    private var enabled by mutableStateOf(true)
    private var nextEnabled by mutableStateOf(true)
    private var fieldShown by mutableStateOf(true)
    private var menuFocused = false

    @Test
    fun theArrowsAnswerWithoutAClick() = inShell {
        press(Key.DirectionLeft)
        press(Key.DirectionRight)

        assertEquals(listOf(PREVIOUS, NEXT), calls)
    }

    @Test
    fun theLastItemHasNoNext() = inShell {
        nextEnabled = false
        press(Key.DirectionRight)
        press(Key.DirectionLeft)

        assertEquals(listOf(PREVIOUS), calls)
    }

    @Test
    fun aHeldArrowMovesOnce() = inShell {
        keys {
            keyDown(Key.DirectionLeft)
            advanceEventTime(HOLD_MILLIS)
            keyUp(Key.DirectionLeft)
        }
        assertEquals(listOf(PREVIOUS), calls)

        press(Key.DirectionLeft)
        assertEquals(listOf(PREVIOUS, PREVIOUS), calls)
    }

    @Test
    fun theArrowsStayQuietWithAModifierOrWhenDisabled() = inShell {
        listOf(Key.CtrlLeft, Key.AltLeft, Key.MetaLeft, Key.ShiftLeft).forEach { modifier ->
            keys { withKeyDown(modifier) { pressKey(Key.DirectionLeft) } }
        }
        enabled = false
        press(Key.DirectionLeft)

        assertEquals(emptyList(), calls)
    }

    @Test
    fun theArrowsStayQuietWhileAFieldIsEditedAndComeBackAfterIt() = inShell {
        onNode(field).performClick()
        waitForIdle()
        press(Key.DirectionLeft)
        assertEquals(emptyList(), calls)

        fieldShown = false
        press(Key.DirectionLeft)
        assertEquals(listOf(PREVIOUS), calls)
    }

    @Test
    fun tabReachesTheMenuAndNothingTakesTheFocusBack() = inShell {
        press(Key.Tab)
        assertTrue(menuFocused)

        press(Key.DirectionLeft)

        assertTrue(menuFocused)
        assertEquals(listOf(PREVIOUS), calls)
    }

    @Test
    fun theShortcutsOfTheShellStillAnswer() = inShell {
        press(Key.N)
        press(Key.DirectionLeft)
        press(Key.N)

        assertEquals(listOf(SHORTCUT, PREVIOUS, SHORTCUT), calls)
    }

    @Test
    fun aScreenOutsideTheShellAnswersToo() = phoneUiTest {
        setThemedContent { Screen(PREVIOUS) }
        awaitNode(field)
        press(Key.DirectionLeft)
        assertEquals(listOf(PREVIOUS), calls)

        onNode(field).performClick()
        waitForIdle()
        press(Key.DirectionLeft)
        assertEquals(listOf(PREVIOUS), calls)

        fieldShown = false
        press(Key.DirectionLeft)
        assertEquals(listOf(PREVIOUS, PREVIOUS), calls)
    }

    @Test
    fun onlyTheResumedScreenAnswersWhenTwoAreComposed() = phoneUiTest {
        setThemedContent {
            Shell {
                Screen(PREVIOUS)
                CompositionLocalProvider(
                    LocalLifecycleOwner provides rememberLifecycleOwner(maxLifecycle = Lifecycle.State.STARTED),
                ) { Screen(previous = "leaving", withField = false) }
            }
        }
        awaitNode(field)
        press(Key.DirectionLeft)

        assertEquals(listOf(PREVIOUS), calls)
    }

    private fun inShell(check: SkikoComposeUiTest.() -> Unit) = phoneUiTest {
        setThemedContent { Shell { Screen(PREVIOUS) } }
        awaitNode(field)
        check()
    }

    @Composable
    private fun Shell(content: @Composable () -> Unit) {
        val sideArrows = remember { SideArrowShortcuts() }
        Column(
            Modifier
                .keyboardShortcuts(mapOf(Key.N to { calls += SHORTCUT }))
                .dispatchSideArrows(sideArrows)
                .holdShortcutsFocus(),
        ) {
            Box(Modifier.onFocusChanged { menuFocused = it.isFocused }.focusable().size(48.dp))
            CompositionLocalProvider(LocalSideArrowShortcuts provides sideArrows, content = content)
        }
    }

    @Composable
    private fun Screen(previous: String, withField: Boolean = true) {
        Box(
            Modifier
                .sideArrowShortcuts(
                    enabled = enabled,
                    nextEnabled = nextEnabled,
                    onPrevious = { calls += previous },
                    onNext = { calls += NEXT },
                )
                .size(200.dp),
        ) {
            if (withField && fieldShown) TextField(state = rememberTextFieldState())
        }
    }

    private fun SkikoComposeUiTest.press(key: Key) = keys { pressKey(key) }

    private fun SkikoComposeUiTest.keys(input: KeyInjectionScope.() -> Unit) {
        waitForIdle()
        onNode(isRoot()).performKeyInput(input)
        waitForIdle()
    }
}
