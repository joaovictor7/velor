package app.velor.core.router.extension

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import kotlin.test.Test
import kotlin.test.assertEquals

class AlertNavigationExtensionsTest {

    private data class Key(val name: String) : NavKey

    private val root = Key("root")
    private val first = Key("first")
    private val second = Key("second")

    private fun stack(vararg keys: NavKey) = NavBackStack<NavKey>(*keys)

    @Test
    fun `GIVEN screens above the root WHEN showing above the root THEN only the destination stays over it`() {
        val stack = stack(root, first, second)

        stack.showAboveRoot(Key("target"))

        assertEquals(listOf<NavKey>(root, Key("target")), stack.toList())
    }

    @Test
    fun `GIVEN no destination WHEN showing above the root THEN goes back to the root`() {
        val stack = stack(root, first, second)

        stack.showAboveRoot(null)

        assertEquals(listOf<NavKey>(root), stack.toList())
    }

    @Test
    fun `GIVEN another screen open WHEN showing on top THEN stacks it`() {
        val stack = stack(root, first)

        stack.showOnTop(second)

        assertEquals(listOf<NavKey>(root, first, second), stack.toList())
    }

    @Test
    fun `GIVEN the destination already on top WHEN showing on top THEN does not repeat it`() {
        val stack = stack(root, first)

        stack.showOnTop(first)

        assertEquals(listOf<NavKey>(root, first), stack.toList())
    }

    @Test
    fun `GIVEN the destination lower in the stack WHEN showing on top THEN brings it up`() {
        val stack = stack(root, first, second)

        stack.showOnTop(first)

        assertEquals(listOf<NavKey>(root, second, first), stack.toList())
    }
}
