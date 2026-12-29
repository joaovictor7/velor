package app.velor.core.designsystem.component.list

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.performClick
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import kotlin.test.Test

private const val NAME = "Viagem"

@OptIn(ExperimentalTestApi::class)
class CheckListRowUiTest {

    @Test
    fun theWholeRowIsOneCheckBoxThatFollowsTheState() = phoneUiTest {
        var checked by mutableStateOf(false)
        setThemedContent { CheckListRow(title = NAME, checked = checked, onCheckedChange = { checked = it }) }
        val row = isToggleable() and hasText(NAME)
        awaitNode(row)
        onNode(row).assertIsOff()

        onNode(row).performClick()

        onNode(row).assertIsOn()
    }
}
