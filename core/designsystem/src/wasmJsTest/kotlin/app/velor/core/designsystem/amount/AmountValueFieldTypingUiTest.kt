package app.velor.core.designsystem.amount

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.text.TextRange
import app.velor.core.designsystem.component.amount.AmountValueField
import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import kotlin.test.Test
import kotlin.test.assertEquals

private val field = SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText)
private val signButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

@OptIn(ExperimentalTestApi::class)
class AmountValueFieldTypingUiTest {

    private var amount = AmountInput()

    private fun typing(initial: AmountInput = AmountInput(), check: ComposeUiTest.() -> Unit) = phoneUiTest {
        amount = initial
        setThemedContent {
            var current by remember { mutableStateOf(initial) }
            AmountValueField(label = "Valor", amount = current, onAmountChange = { current = it; amount = it })
        }
        awaitNode(field)
        check()
    }

    private fun ComposeUiTest.type(text: String) {
        text.forEach {
            onNode(field).performTextInput(it.toString())
            waitForIdle()
        }
    }

    private fun ComposeUiTest.erase() {
        onNode(field).performKeyInput { pressKey(Key.Backspace) }
        waitForIdle()
    }

    private fun ComposeUiTest.assertShows(value: String, cents: Long) {
        waitForIdle()
        val config = onNode(field).fetchSemanticsNode().config
        val shown = config[SemanticsProperties.EditableText].text
        assertEquals(value, shown.replace('\u00A0', ' ').replace('\u2212', '-'))
        assertEquals(cents, amount.cents)
        assertEquals(TextRange(shown.length), config[SemanticsProperties.TextSelectionRange])
    }

    @Test
    fun digits_fill_the_cents_from_the_right() = typing {
        onNode(field).performClick()
        type("345")
        assertShows("R$ 3,45", 345L)
    }

    @Test
    fun a_typed_zero_then_digits_and_erasing() = typing {
        onNode(field).performClick()
        type("0")
        assertShows("R$ 0,00", 0L)
        type("345")
        assertShows("R$ 3,45", 345L)
        erase()
        assertShows("R$ 0,34", 34L)
        repeat(3) { erase() }
        assertShows("R$ 0,00", 0L)
        type("7")
        assertShows("R$ 0,07", 7L)
    }

    @Test
    fun a_touch_in_the_middle_still_types_at_the_end() = typing(AmountInput.of(123_456L)) {
        onNode(field).performTouchInput { click(center.copy(x = 4f)) }
        waitForIdle()
        type("7")
        assertShows("R$ 12.345,67", 1_234_567L)
    }

    @Test
    fun a_moved_cursor_goes_back_to_the_end() = typing(AmountInput.of(345L)) {
        onNode(field).performClick()
        onNode(field).performTextInputSelection(TextRange(0))
        type("9")
        assertShows("R$ 34,59", 3459L)
    }

    @Test
    fun typing_over_a_full_selection_replaces_the_amount() = typing(AmountInput.of(123_456L)) {
        onNode(field).performClick()
        onNode(field).performTextInputSelection(TextRange(0, "123456".length))
        type("9")
        assertShows("R$ 0,09", 9L)
    }

    @Test
    fun the_sign_button_flips_the_sign_and_typing_stays_at_the_end() = typing(AmountInput.of(345L)) {
        onNode(field).performClick()
        onNode(signButton).performClick()
        assertShows("-R$ 3,45", -345L)
        type("6")
        assertShows("-R$ 34,56", -3456L)
        onNode(signButton).performClick()
        assertShows("R$ 34,56", 3456L)
    }
}
