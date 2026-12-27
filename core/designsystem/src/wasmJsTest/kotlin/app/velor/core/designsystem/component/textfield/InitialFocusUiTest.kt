package app.velor.core.designsystem.component.textfield

import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.extension.rememberExpandedWindowInitialFocus
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import kotlin.test.Test

private val field = SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText)

@OptIn(ExperimentalTestApi::class)
class InitialFocusUiTest {

    @Test
    fun an_expanded_window_starts_on_the_field() = phoneUiTest {
        show(WindowWidthClass.Expanded)

        onNode(field).assertIsFocused()
    }

    @Test
    fun a_compact_window_leaves_the_field_alone() = phoneUiTest {
        show(WindowWidthClass.Compact)

        onNode(field).assertIsNotFocused()
    }

    @Test
    fun a_medium_window_leaves_the_field_alone() = phoneUiTest {
        show(WindowWidthClass.Medium)

        onNode(field).assertIsNotFocused()
    }

    private suspend fun SkikoComposeUiTest.show(widthClass: WindowWidthClass) {
        setThemedContent {
            CompositionLocalProvider(LocalWindowWidthClass provides widthClass) {
                TextField(
                    modifier = Modifier.focusRequester(rememberExpandedWindowInitialFocus()),
                    state = rememberTextFieldState(),
                )
            }
        }
        awaitNode(field)
        waitForIdle()
    }
}
