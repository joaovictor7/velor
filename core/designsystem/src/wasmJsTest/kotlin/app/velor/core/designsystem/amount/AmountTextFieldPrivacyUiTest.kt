package app.velor.core.designsystem.amount

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import app.velor.core.designsystem.component.amount.AmountTextField
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.util.HIDDEN_AMOUNT
import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val field = SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText)

@OptIn(ExperimentalTestApi::class)
class AmountTextFieldPrivacyUiTest {

    private fun shown(privacy: Boolean, amount: AmountInput, check: (String) -> Unit) = phoneUiTest {
        setThemedContent {
            CompositionLocalProvider(LocalPrivacy provides privacy) {
                AmountTextField(label = "Valor", amount = amount, onAmountChange = {})
            }
        }
        awaitNode(field)
        val config = onNode(field).fetchSemanticsNode().config
        check(config[SemanticsProperties.EditableText].text + " " + config.getOrNull(SemanticsProperties.ContentDescription))
    }

    @Test
    fun hidden_values_mask_a_prefilled_amount() = shown(privacy = true, amount = AmountInput.prefilled(123_450L)) {
        assertTrue(HIDDEN_AMOUNT in it, it)
        assertFalse("234" in it, it)
    }

    @Test
    fun hidden_values_keep_the_mask_without_a_sign_until_it_is_inverted() {
        listOf(123_450L, -123_450L).forEach { cents ->
            shown(privacy = true, amount = AmountInput.prefilled(cents)) {
                assertTrue(it.startsWith(HIDDEN_AMOUNT), it)
                assertFalse(it.any(Char::isDigit), it)
            }
        }
    }

    @Test
    fun hidden_values_show_only_the_sign_the_person_chose() {
        listOf(123_450L to "\u2212", -123_450L to "+").forEach { (cents, sign) ->
            shown(privacy = true, amount = AmountInput.prefilled(cents).typed("-")) {
                assertTrue(it.startsWith(sign + HIDDEN_AMOUNT), it)
                assertFalse(it.any(Char::isDigit), it)
            }
        }
    }

    @Test
    fun visible_values_show_a_prefilled_amount() = shown(privacy = false, amount = AmountInput.prefilled(123_450L)) {
        assertTrue("1.234,50" in it, it)
    }

    @Test
    fun hidden_values_keep_what_the_person_typed() = shown(privacy = true, amount = AmountInput.of(123_450L)) {
        assertTrue("1.234,50" in it, it)
    }
}
