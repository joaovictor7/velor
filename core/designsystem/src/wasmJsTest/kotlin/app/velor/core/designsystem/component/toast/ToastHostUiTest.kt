package app.velor.core.designsystem.component.toast

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private const val MESSAGE = "Lançamento excluído"

@OptIn(ExperimentalTestApi::class)
class ToastHostUiTest {

    @Test
    fun tappingTheToastClosesItWithoutRunningTheAction() = phoneUiTest {
        val state = ToastState()
        var runs = 0
        setThemedContent { ToastHost(state = state) }
        runOnIdle { state.show(message = MESSAGE, actionLabel = "Desfazer", onAction = { runs++ }) }
        awaitNode(hasText(MESSAGE))
        assertNotNull(state.current)

        onNodeWithText(MESSAGE).performTouchInput { click(Offset(height / 2f, height / 2f)) }
        waitForIdle()

        assertNull(state.current)
        assertEquals(0, runs)
    }
}
