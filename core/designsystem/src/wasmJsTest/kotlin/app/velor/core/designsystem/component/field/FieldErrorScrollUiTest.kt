package app.velor.core.designsystem.component.field

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.textfield.TextField
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val ERROR = "Informe um nome"
private val input = SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText)

@OptIn(ExperimentalTestApi::class)
class FieldErrorScrollUiTest {

    @Test
    fun an_error_that_comes_up_on_the_focused_field_scrolls_into_view() = phoneUiTest {
        val form = show()

        onNode(input).requestFocus()
        waitForIdle()
        assertEquals(0, form.scroll.value)
        form.error = ERROR
        awaitNode(hasText(ERROR))
        waitForIdle()

        assertTrue(form.scroll.maxValue > 0, "the error must not fit before scrolling")
        assertEquals(form.scroll.maxValue, form.scroll.value)
        onNode(hasText(ERROR)).assertIsDisplayed()
    }

    @Test
    fun an_error_on_a_field_without_the_focus_does_not_scroll() = phoneUiTest {
        val form = show()

        form.error = ERROR
        awaitNode(hasText(ERROR))
        waitForIdle()

        assertTrue(form.scroll.maxValue > 0, "the error must not fit before scrolling")
        assertEquals(0, form.scroll.value)
    }

    private class Form {
        var error by mutableStateOf<String?>(null)
        lateinit var scroll: ScrollState
    }

    /** The input fits in the viewport and ends at its bottom, so whatever comes under it is out of sight. */
    private suspend fun SkikoComposeUiTest.show(): Form {
        val form = Form()
        setThemedContent {
            form.scroll = rememberScrollState()
            Column(modifier = Modifier.height(200.dp).verticalScroll(form.scroll)) {
                Spacer(modifier = Modifier.height(128.dp))
                Field(label = "Nome", error = form.error) { fieldModifier ->
                    TextField(modifier = fieldModifier, state = rememberTextFieldState())
                }
            }
        }
        awaitNode(input)
        waitForIdle()
        return form
    }
}
