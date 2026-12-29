package app.velor.core.designsystem.extension

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.KeyInjectionScope
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.rememberLifecycleOwner
import app.velor.core.designsystem.component.navigation.NavBarItem
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.component.textfield.TextField
import app.velor.core.designsystem.component.toast.ToastState
import app.velor.core.designsystem.composition.LocalToastState
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_nav_ledger
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import org.w3c.dom.events.KeyboardEvent
import org.w3c.dom.events.KeyboardEventInit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours

private const val PREVIOUS = "previous"
private const val NEXT = "next"
private const val SHORTCUT = "shortcut"
private const val UNDO = "undo"
private const val HELD_REPEATS = 3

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
        assertTrue(leftDown(repeat = false))
        repeat(HELD_REPEATS) { assertTrue(leftDown(repeat = true)) }
        assertEquals(listOf(PREVIOUS), calls)

        leftDown(repeat = false)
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
    fun aFullScreenAnswersToo() = phoneUiTest {
        setThemedContent { AppScaffold { Screen(PREVIOUS) } }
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
    fun theToastOfAFullScreenKeepsTheFocus() = phoneUiTest {
        val toastState = ToastState().apply {
            show(message = "saved", actionLabel = UNDO, onAction = {}, duration = 1.hours)
        }
        val undo = hasText(UNDO) and hasClickAction()
        setThemedContent {
            CompositionLocalProvider(LocalToastState provides toastState) {
                AppScaffold { Screen(PREVIOUS, withField = false) }
            }
        }
        awaitNode(undo)
        press(Key.Tab)
        press(Key.Tab)
        onNode(undo).assertIsFocused()

        press(Key.DirectionLeft)

        onNode(undo).assertIsFocused()
        assertEquals(listOf(PREVIOUS), calls)
    }

    @Test
    fun aFocusedButtonKeepsTheFocusWhenTheShortcutArrives() = phoneUiTest {
        var shortcutShown by mutableStateOf(false)
        var buttonFocused = false
        val button = FocusRequester()
        setThemedContent {
            AppScaffold {
                Box(
                    Modifier
                        .focusRequester(button)
                        .onFocusChanged { buttonFocused = it.isFocused }
                        .focusable()
                        .size(48.dp),
                )
                if (shortcutShown) Screen(PREVIOUS, withField = false)
            }
        }
        runOnIdle { button.requestFocus() }
        waitForIdle()
        assertTrue(buttonFocused)

        shortcutShown = true
        press(Key.DirectionLeft)

        assertTrue(buttonFocused)
        assertEquals(listOf(PREVIOUS), calls)
    }

    @Test
    fun aFullScreenWithoutTheShortcutTakesNoFocus() = phoneUiTest {
        var scaffoldFocused = false
        setThemedContent {
            AppScaffold(Modifier.onFocusChanged { scaffoldFocused = it.hasFocus }) {
                TextField(state = rememberTextFieldState())
            }
        }
        awaitNode(field)

        assertFalse(scaffoldFocused)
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
        AppScaffold(
            modifier = Modifier
                .keyboardShortcuts(mapOf(Key.N to { calls += SHORTCUT }))
                .holdShortcutsFocus(),
            topBar = { Box(Modifier.onFocusChanged { menuFocused = it.isFocused }.focusable().size(48.dp)) },
            destinations = listOf(NavBarItem(Res.drawable.ic_nav_ledger, "ledger", selected = true) {}),
            content = content,
        )
    }

    @Composable
    private fun Screen(previous: String, withField: Boolean = true) {
        SideArrowShortcutsEffect(
            enabled = enabled,
            nextEnabled = nextEnabled,
            onPrevious = { calls += previous },
            onNext = { calls += NEXT },
        )
        Box(Modifier.size(200.dp)) {
            if (withField && fieldShown) TextField(state = rememberTextFieldState())
        }
    }

    @OptIn(InternalComposeUiApi::class)
    private fun SkikoComposeUiTest.leftDown(repeat: Boolean): Boolean {
        waitForIdle()
        val consumed = onNode(isRoot()).performKeyPress(
            KeyEvent(
                key = Key.DirectionLeft,
                type = KeyEventType.KeyDown,
                nativeEvent = KeyboardEvent("keydown", KeyboardEventInit(key = "ArrowLeft", repeat = repeat)),
            ),
        )
        waitForIdle()
        return consumed
    }

    private fun SkikoComposeUiTest.press(key: Key) = keys { pressKey(key) }

    private fun SkikoComposeUiTest.keys(input: KeyInjectionScope.() -> Unit) {
        waitForIdle()
        onNode(isRoot()).performKeyInput(input)
        waitForIdle()
    }
}
