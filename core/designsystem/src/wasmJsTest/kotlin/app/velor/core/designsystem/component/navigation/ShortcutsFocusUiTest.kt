package app.velor.core.designsystem.component.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.textfield.TextField
import app.velor.core.designsystem.extension.holdShortcutsFocus
import app.velor.core.designsystem.extension.keyboardShortcuts
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import kotlin.test.Test
import kotlin.test.assertEquals

private val field = SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText)

@OptIn(ExperimentalTestApi::class)
class ShortcutsFocusUiTest {

    @Test
    fun shortcuts_answer_without_a_click_and_stay_quiet_while_a_field_is_edited() = phoneUiTest {
        var pressed = 0
        lateinit var focusManager: FocusManager
        setThemedContent {
            focusManager = LocalFocusManager.current
            Box(Modifier.keyboardShortcuts(mapOf(Key.N to { pressed++ })).holdShortcutsFocus().size(200.dp)) {
                TextField(state = rememberTextFieldState())
            }
        }
        awaitNode(field)

        fun press() {
            onNode(isRoot()).performKeyInput { pressKey(Key.N) }
            waitForIdle()
        }

        press()
        assertEquals(1, pressed)

        onNode(field).performClick()
        waitForIdle()
        press()
        assertEquals(1, pressed)

        runOnIdle { focusManager.clearFocus() }
        waitForIdle()
        press()
        assertEquals(2, pressed)
    }
}
