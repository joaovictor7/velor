@file:OptIn(ExperimentalWasmJsInterop::class)

package app.velor.core.ui.file

import kotlinx.coroutines.test.runTest
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

private fun jsFile(name: String, content: String): JsAny = js("new File([content], name)")

class FileExchangeWasmJsTest {

    @Test
    fun choosingWithoutAUserGestureIsACancellationInsteadOfAnEndlessWait() = runTest {
        assertNull(chooseFile(".zip"))
    }

    @Test
    fun noChosenFileIsACancellation() = runTest {
        assertEquals(PickResult.Cancelled, readChosenFile(null, maxBytes = 10))
    }

    @Test
    fun aFileAboveTheLimitIsRefused() = runTest {
        assertEquals(PickResult.TooLarge(4), readChosenFile(jsFile("a.zip", "abcd"), maxBytes = 3))
    }

    @Test
    fun aFileAtTheLimitIsReadWhole() = runTest {
        val result = readChosenFile(jsFile("a.zip", "abç"), maxBytes = 4) as PickResult.Picked

        assertEquals("a.zip", result.name)
        assertContentEquals("abç".encodeToByteArray(), result.bytes)
    }
}
