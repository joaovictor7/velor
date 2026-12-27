package app.velor.core.testing.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.platform.SystemFont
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

@OptIn(ExperimentalTestApi::class, ExperimentalTextApi::class)
suspend fun SkikoComposeUiTest.setThemedContent(content: @Composable () -> Unit) {
    var fontsLoaded = false
    setContent {
        VelorTheme {
            val families = listOf(VelorTheme.typography.sans, VelorTheme.typography.mono)
            fontsLoaded = families.flatMap { (it as FontListFontFamily).fonts }.none { it is SystemFont }
            content()
        }
    }
    await("app fonts") { fontsLoaded }
}

/** Strings and fonts load in the browser's event loop, which only runs while the test is suspended. */
@OptIn(ExperimentalTestApi::class)
suspend fun SkikoComposeUiTest.awaitNode(matcher: SemanticsMatcher) =
    await(matcher.description) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

@OptIn(ExperimentalTestApi::class)
private suspend fun SkikoComposeUiTest.await(description: String, ready: () -> Boolean) {
    repeat(ATTEMPTS) {
        waitForIdle()
        if (ready()) return
        withContext(Dispatchers.Default) { delay(PAUSE_MILLIS) }
    }
    fail("Timed out waiting for: $description")
}
