package app.velor.core.designsystem.component.textfield

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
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
import app.velor.core.designsystem.extension.escapeGoesBack
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import kotlin.test.Test
import kotlin.test.assertEquals

private val field = SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText)

@OptIn(ExperimentalTestApi::class)
class EscapeGoesBackUiTest {

    @Test
    fun an_expanded_window_goes_back_once_from_a_focused_field() = phoneUiTest {
        assertEquals(1, backsAfterEscape(WindowWidthClass.Expanded))
    }

    @Test
    fun a_medium_window_does_not_go_back_from_a_focused_field() = phoneUiTest {
        assertEquals(0, backsAfterEscape(WindowWidthClass.Medium))
    }

    @Test
    fun a_medium_window_goes_back_once_when_asked_from_medium() = phoneUiTest {
        assertEquals(1, backsAfterEscape(WindowWidthClass.Medium, from = WindowWidthClass.Medium))
    }

    @Test
    fun a_compact_window_does_not_go_back_when_asked_from_medium() = phoneUiTest {
        assertEquals(0, backsAfterEscape(WindowWidthClass.Compact, from = WindowWidthClass.Medium))
    }

    private suspend fun SkikoComposeUiTest.backsAfterEscape(
        widthClass: WindowWidthClass,
        from: WindowWidthClass = WindowWidthClass.Expanded,
    ): Int {
        var backs = 0
        setThemedContent {
            CompositionLocalProvider(
                LocalWindowWidthClass provides widthClass,
                LocalNavigationEventDispatcherOwner provides rememberNavigationEventDispatcherOwner(parent = null),
            ) {
                BackInterceptor(enabled = true) { backs++ }
                Box(modifier = Modifier.escapeGoesBack(from)) {
                    TextField(state = rememberTextFieldState())
                }
            }
        }
        awaitNode(field)
        onNode(field).performClick()
        onNode(field).assertIsFocused()

        onNode(field).performKeyInput { pressKey(Key.Escape) }
        waitForIdle()

        return backs
    }
}
