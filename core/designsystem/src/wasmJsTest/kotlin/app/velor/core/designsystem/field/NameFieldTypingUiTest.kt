package app.velor.core.designsystem.field

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.performTextInput
import app.velor.core.designsystem.component.field.NameField
import app.velor.core.designsystem.component.field.NameSiglaFields
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import kotlin.test.Test
import kotlin.test.assertEquals

private val field = SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText)

@OptIn(ExperimentalTestApi::class)
class NameFieldTypingUiTest {

    private var owned by mutableStateOf("")
    private val reported = mutableListOf<String>()

    private fun report(text: String) {
        reported += text
        owned = text
    }

    private fun nameField(saved: String = "", check: ComposeUiTest.() -> Unit) = phoneUiTest {
        owned = saved
        reported.clear()
        setThemedContent {
            NameField(name = owned, nameError = false, placeholder = "", onNameChange = ::report)
        }
        awaitNode(field)
        check()
    }

    private fun siglaField(saved: String = "", check: ComposeUiTest.() -> Unit) = phoneUiTest {
        owned = saved
        reported.clear()
        setThemedContent {
            NameSiglaFields(
                name = "Conta",
                sigla = owned,
                nameError = false,
                siglaError = false,
                namePlaceholder = "",
                onNameChange = {},
                onSiglaChange = ::report,
            )
        }
        awaitNode(field)
        check()
    }

    private fun ComposeUiTest.type(text: String, index: Int = 0) {
        text.forEach {
            onAllNodes(field)[index].performTextInput(it.toString())
            waitForIdle()
        }
    }

    private fun ComposeUiTest.assertShows(value: String, index: Int = 0) {
        waitForIdle()
        val config = onAllNodes(field)[index].fetchSemanticsNode().config
        assertEquals(value, config[SemanticsProperties.EditableText].text)
    }

    @Test
    fun a_typed_name_is_reported_with_a_capital_letter() = nameField {
        type("nubank")
        assertShows("Nubank")
        assertEquals("Nubank", reported.last())
    }

    @Test
    fun a_saved_name_stays_as_it_is_until_edited() = nameField(saved = "nubank") {
        assertShows("nubank")
        assertEquals(emptyList(), reported)
        type("s")
        assertShows("Nubanks")
        assertEquals(listOf("Nubanks"), reported)
    }

    @Test
    fun the_owner_can_replace_the_name() = nameField {
        type("nu")
        owned = "inter"
        assertShows("inter")
        assertEquals("Nu", reported.last())
    }

    @Test
    fun a_typed_sigla_is_reported_in_upper_case() = siglaField {
        type("abc", index = 1)
        assertShows("AB", index = 1)
        assertEquals(listOf("A", "AB"), reported)
    }

    @Test
    fun the_owner_can_replace_the_sigla() = siglaField(saved = "NU") {
        assertShows("NU", index = 1)
        assertEquals(emptyList(), reported)
        owned = "IN"
        assertShows("IN", index = 1)
        assertEquals(emptyList(), reported)
    }
}
