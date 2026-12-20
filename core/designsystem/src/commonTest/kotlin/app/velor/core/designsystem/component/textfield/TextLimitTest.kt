package app.velor.core.designsystem.component.textfield

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import kotlin.test.Test
import kotlin.test.assertEquals

class TextLimitTest {

    private fun typed(limit: InputTransformation, text: String): String {
        val state = TextFieldState()
        state.edit {
            append(text)
            with(limit) { transformInput() }
        }
        return state.text.toString()
    }

    @Test
    fun `GIVEN a longer text WHEN typed THEN the field never holds more than the limit`() {
        assertEquals("Nubank", typed(textLimit(6), "Nubank Gold"))
    }

    @Test
    fun `GIVEN lower case letters WHEN typed in an upper case field THEN they show in upper case and cut`() {
        assertEquals("NU", typed(textLimit(2, upperCase = true), "nubank"))
    }

    @Test
    fun `GIVEN a text within the limit WHEN typed THEN it is untouched`() {
        assertEquals("Conta", typed(textLimit(40), "Conta"))
    }
}
