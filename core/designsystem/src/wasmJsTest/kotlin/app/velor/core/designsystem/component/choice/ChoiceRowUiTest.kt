package app.velor.core.designsystem.component.choice

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import app.velor.core.designsystem.component.currency.CurrencyList
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ChoiceRowUiTest {

    @Test
    fun onlyTheChosenRowIsSelectedAndATapReportsItsRow() = phoneUiTest {
        val tapped = mutableListOf<String>()
        setThemedContent {
            androidx.compose.foundation.layout.Column {
                listOf("08:00", "09:00").forEach { time ->
                    ChoiceRow(title = time, selected = time == "09:00", onClick = { tapped += time })
                }
            }
        }
        awaitNode(hasText("08:00"))

        onNode(hasText("08:00")).assertIsNotSelected().performClick()
        onNode(hasText("09:00")).assertIsSelected()

        assertEquals(listOf("08:00"), tapped)
    }

    @Test
    fun theCurrencySheetRowsShowTheCodeAndSelectTheChosenOne() = phoneUiTest {
        val tapped = mutableListOf<String>()
        setThemedContent { CurrencyList(selected = "BRL", onSelect = { tapped += it }) }
        awaitNode(hasText("BRL", substring = true))

        onNode(hasText("BRL", substring = true)).assertIsSelected()
        onNode(hasText("USD", substring = true)).assertIsNotSelected().performClick()

        assertEquals(listOf("USD"), tapped)
    }
}
