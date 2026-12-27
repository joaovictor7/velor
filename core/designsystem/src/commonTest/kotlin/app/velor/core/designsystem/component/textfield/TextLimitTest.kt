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
    fun `GIVEN lower case letters WHEN shown in an upper case field THEN the typed text is the one limited`() {
        assertEquals("nu", typed(textLimit(2), "nubank"))
        val state = TextFieldState("nß")
        state.edit { with(CasingOutput({ it.upperCaseSameLength() }) { null }) { transformOutput() } }
        assertEquals("Nß", state.text.toString())
    }

    @Test
    fun `GIVEN a text within the limit WHEN typed THEN it is untouched`() {
        assertEquals("Conta", typed(textLimit(40), "Conta"))
    }

    private fun shown(text: String, keeping: String? = null): String {
        val state = TextFieldState(text)
        state.edit { with(capitalizeFirstLetter { keeping }) { transformOutput() } }
        return state.text.toString()
    }

    @Test
    fun `GIVEN a lower case first letter WHEN shown THEN only it goes up`() {
        assertEquals("N", shown("n"))
        assertEquals("Nubank gold", shown("nubank gold"))
        assertEquals("Élan", shown("élan"))
    }

    @Test
    fun `GIVEN a first character without upper case WHEN shown THEN the text is untouched`() {
        listOf("", "1a", "  ", "-a", "ß", "ŉ", "McDonald").forEach {
            assertEquals(it, shown(it))
        }
    }

    @Test
    fun `GIVEN leading spaces WHEN shown or saved THEN the first letter goes up`() {
        assertEquals(" João", shown(" joão"))
        assertEquals(" João", " joão".capitalizeFirst())
    }

    @Test
    fun `GIVEN the text set by the owner WHEN shown THEN it stays as saved`() {
        assertEquals("nubank", shown("nubank", keeping = "nubank"))
        assertEquals("Nubanks", shown("nubanks", keeping = "nubank"))
    }
}
