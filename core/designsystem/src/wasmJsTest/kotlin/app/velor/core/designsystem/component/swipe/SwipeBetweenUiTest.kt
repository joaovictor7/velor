package app.velor.core.designsystem.component.swipe

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performTouchInput
import app.velor.core.designsystem.component.text.Text
import app.velor.core.testing.ui.awaitNode
import app.velor.core.testing.ui.phoneUiTest
import app.velor.core.testing.ui.setThemedContent
import kotlin.test.Test
import kotlin.test.assertEquals

private const val CONTENT = "Dezembro"
private const val PREVIOUS = "previous"
private const val NEXT = "next"
private const val STEPS = 5

@OptIn(ExperimentalTestApi::class)
class SwipeBetweenUiTest {
    private val calls = mutableListOf<String>()

    @Test
    fun draggingLeftAsksForTheNextItem() = phoneUiTest {
        show(nextEnabled = true)

        drag { moveSideways(-150f) }

        assertEquals(listOf(NEXT), calls)
    }

    @Test
    fun draggingLeftAtTheLastItemAsksForNothing() = phoneUiTest {
        show(nextEnabled = false)

        drag { moveSideways(-150f) }

        assertEquals(emptyList(), calls)
    }

    @Test
    fun goingBackToTheRightAtTheLastItemAsksForThePreviousOne() = phoneUiTest {
        show(nextEnabled = false)

        drag {
            moveSideways(-100f)
            moveSideways(250f)
        }

        assertEquals(listOf(PREVIOUS), calls)
    }

    private suspend fun SkikoComposeUiTest.show(nextEnabled: Boolean) {
        setThemedContent {
            SwipeBetween(
                modifier = Modifier.fillMaxSize(),
                contentKey = CONTENT,
                previousLabel = "Novembro",
                nextLabel = "Janeiro",
                nextEnabled = nextEnabled,
                onPrevious = { calls += PREVIOUS },
                onNext = { calls += NEXT },
            ) {
                Text(modifier = Modifier.followsSwipe(), text = CONTENT)
            }
        }
        awaitNode(hasText(CONTENT))
    }

    private fun SkikoComposeUiTest.drag(moves: TouchInjectionScope.() -> Unit) {
        onNode(isRoot()).performTouchInput {
            down(center)
            moves()
            up()
        }
        waitForIdle()
    }

    private fun TouchInjectionScope.moveSideways(distance: Float) =
        repeat(STEPS) { moveBy(Offset(distance / STEPS, 0f)) }
}
