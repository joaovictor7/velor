package app.velor.core.designsystem.component.chip

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.performClick
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import kotlin.test.Test
import kotlin.test.assertEquals

private const val TEXT = "Viagem"
private const val DESCRIPTION = "Abrir tag Viagem"

@OptIn(ExperimentalTestApi::class)
class ActionChipUiTest {

    @Test
    fun theChipSaysItsDescriptionAndAnswersTheTap() = phoneUiTest {
        var taps = 0
        setThemedContent { ActionChip(text = TEXT, description = DESCRIPTION, onClick = { taps++ }) }
        val chip = hasClickAction() and hasContentDescription(DESCRIPTION)
        awaitNode(chip)

        onNode(chip).performClick()

        assertEquals(1, taps)
    }
}
