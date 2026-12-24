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
import kotlin.time.Duration.Companion.seconds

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

    @Test
    fun theToastClosesOnTimeAndTheOldCountDoesNotCloseTheNextOne() = phoneUiTest {
        val state = ToastState()
        setThemedContent { ToastHost(state = state) }
        mainClock.autoAdvance = false
        runOnIdle { state.show(message = MESSAGE, duration = 4.seconds) }
        mainClock.advanceTimeBy(3_000)
        runOnIdle { state.show(message = "Salvo", duration = 4.seconds) }

        mainClock.advanceTimeBy(2_000)
        assertEquals("Salvo", state.current?.message)

        mainClock.advanceTimeBy(2_500)
        assertNull(state.current)
    }
}
