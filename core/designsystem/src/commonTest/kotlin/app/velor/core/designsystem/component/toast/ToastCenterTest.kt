package app.velor.core.designsystem.component.toast

import app.velor.core.designsystem.component.toast.enums.ToastKind
import app.velor.core.testing.BaseTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ToastCenterTest : BaseTest() {

    private val reported = mutableListOf<String>()
    private val center = ToastCenter(
        scope = CoroutineScope(UnconfinedTestDispatcher()),
        failureMessage = { "failed" },
        reportFailure = { reported += it },
    )

    private fun ToastCenter.trigger() = state.current?.onAction?.invoke()

    @Test
    fun `GIVEN a toast WHEN another one is shown THEN it replaces the first`() {
        center.show("first")
        center.show("second")

        assertEquals("second", center.state.current?.message)
    }

    @Test
    fun `GIVEN a replaced toast WHEN its old id is dismissed THEN the new toast stays`() {
        val state = ToastState()
        val oldId = state.show("first")
        state.show("second")

        state.dismiss(oldId)

        assertEquals("second", state.current?.message)
    }

    @Test
    fun `GIVEN a toast with action WHEN triggered twice THEN the action runs once and the toast closes`() {
        var runs = 0
        center.show("done", actionLabel = "Undo") { runs++ }
        val action = assertNotNull(center.state.current?.onAction)

        action()
        action()

        assertEquals(1, runs)
        assertNull(center.state.current)
    }

    @Test
    fun `GIVEN an action that fails WHEN triggered THEN only the error type is reported and a failure toast shows`() {
        center.show("done", actionLabel = "Undo") { error("secret value 42") }

        center.trigger()

        assertEquals(listOf("IllegalStateException"), reported)
        assertEquals("failed", center.state.current?.message)
        assertEquals(ToastKind.Error, center.state.current?.kind)
        assertNull(center.state.current?.onAction)
    }

    @Test
    fun `GIVEN a running action WHEN the session changes THEN it is cancelled and the toast cleared`() {
        center.bindSession("user-a")
        val gate = CompletableDeferred<Unit>()
        var finished = false
        center.show("done", actionLabel = "Undo") {
            gate.await()
            finished = true
        }
        center.trigger()

        center.bindSession("user-b")
        gate.complete(Unit)

        assertFalse(finished)
        assertNull(center.state.current)
    }

    @Test
    fun `GIVEN a toast of the previous user WHEN the session changes THEN nothing is left to trigger`() {
        center.bindSession("user-a")
        center.show("done", actionLabel = "Undo") { }
        val stale = assertNotNull(center.state.current?.onAction)

        center.bindSession("user-b")
        var runs = 0
        center.show("other", actionLabel = "Undo") { runs++ }
        stale()

        assertEquals(0, runs)
        assertEquals("other", center.state.current?.message)
    }

    @Test
    fun `GIVEN an action created by another user WHEN triggered after the session changed THEN it is refused`() {
        center.bindSession("user-a")
        var ran = false
        center.show("done", actionLabel = "Undo") { ran = true }
        val stale = assertNotNull(center.state.current?.onAction)

        center.bindSession("user-b")
        stale()

        assertFalse(ran)
    }

    @Test
    fun `GIVEN the same user WHEN the session is bound again THEN the toast stays`() {
        center.bindSession("user-a")
        center.show("done")

        center.bindSession("user-a")

        assertTrue(center.state.current != null)
    }

    @Test
    fun `GIVEN no toast WHEN showing when empty THEN it shows at once`() = runTest {
        center.showWhenEmpty({ "news" })

        assertEquals("news", center.state.current?.message)
    }

    @Test
    fun `GIVEN a toast on screen WHEN showing when empty THEN it waits for the toast to leave`() = runTest {
        center.show("done", actionLabel = "Undo") { }
        val waiting = launch(UnconfinedTestDispatcher(testScheduler)) { center.showWhenEmpty({ "news" }) }
        assertEquals("done", center.state.current?.message)

        center.state.dismiss(assertNotNull(center.state.current).id)

        assertTrue(waiting.isCompleted)
        assertEquals("news", center.state.current?.message)
    }

    @Test
    fun `GIVEN a waiting toast WHEN the session changes THEN it is dropped`() = runTest {
        center.bindSession("user-a")
        center.show("done")
        val waiting = launch(UnconfinedTestDispatcher(testScheduler)) { center.showWhenEmpty({ "news" }) }

        center.bindSession("user-b")

        assertTrue(waiting.isCompleted)
        assertNull(center.state.current)
    }

    @Test
    fun `GIVEN a waiting toast WHEN it may no longer show THEN it is dropped`() = runTest {
        var allowed = true
        center.show("done")
        val waiting = launch(UnconfinedTestDispatcher(testScheduler)) {
            center.showWhenEmpty({ "news" }, canShow = { allowed })
        }

        allowed = false
        center.state.clear()

        assertTrue(waiting.isCompleted)
        assertNull(center.state.current)
    }

    @Test
    fun `GIVEN a message still loading WHEN the session changes THEN it is dropped`() = runTest {
        center.bindSession("user-a")
        val loaded = CompletableDeferred<String>()
        val waiting = launch(UnconfinedTestDispatcher(testScheduler)) { center.showWhenEmpty({ loaded.await() }) }

        center.bindSession("user-b")
        loaded.complete("news")

        assertTrue(waiting.isCompleted)
        assertNull(center.state.current)
    }
}
