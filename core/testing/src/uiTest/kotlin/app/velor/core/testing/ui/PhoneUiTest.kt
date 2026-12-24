package app.velor.core.testing.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import app.velor.core.designsystem.theme.VelorTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.test.fail

const val PHONE_WIDTH = 360f
const val PHONE_HEIGHT = 800f
private const val ATTEMPTS = 100
private const val PAUSE_MILLIS = 20L

@OptIn(ExperimentalTestApi::class)
fun phoneUiTest(fontScale: Float = 1f, block: suspend SkikoComposeUiTest.() -> Unit) =
    runSkikoComposeUiTest(
        size = Size(PHONE_WIDTH, PHONE_HEIGHT),
        density = Density(density = 1f, fontScale = fontScale),
        block = block,
    )

@OptIn(ExperimentalTestApi::class)
fun SkikoComposeUiTest.setThemedContent(content: @Composable () -> Unit) = setContent {
    VelorTheme(content = content)
}

/** Strings load in the browser's event loop, which only runs while the test is suspended. */
@OptIn(ExperimentalTestApi::class)
suspend fun SkikoComposeUiTest.awaitNode(matcher: SemanticsMatcher) {
    repeat(ATTEMPTS) {
        waitForIdle()
        if (onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()) return
        withContext(Dispatchers.Default) { delay(PAUSE_MILLIS) }
    }
    fail("No node: ${matcher.description}")
}
