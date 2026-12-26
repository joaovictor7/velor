package app.velor.core.router.extension

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import app.velor.core.router.enums.NavigationMode
import app.velor.core.router.model.NavigationModel
import kotlin.test.Test
import kotlin.test.assertEquals

class NavBackStackExtensionsTest {

    private data object First : NavKey
    private data object Second : NavKey

    @Test
    fun `GIVEN a single entry WHEN navigating back THEN the last entry stays`() {
        val stack = NavBackStack<NavKey>(First)

        stack.navigateBack()

        assertEquals(listOf<NavKey>(First), stack.toList())
    }

    @Test
    fun `GIVEN two entries WHEN navigating back THEN the top one is removed`() {
        val stack = NavBackStack(First, Second)

        stack.navigateBack()

        assertEquals(listOf<NavKey>(First), stack.toList())
    }

    @Test
    fun `GIVEN a key already on top WHEN navigating to it THEN the stack does not change`() {
        val stack = NavBackStack(First, Second)

        stack.navigateTo(NavigationModel(Second))
        stack.navigateTo(NavigationModel(Second, NavigationMode.REMOVE_CURRENT_SCREEN))
        stack.navigateTo(NavigationModel(Second, NavigationMode.SAVE_SCREEN_STATE))

        assertEquals(listOf(First, Second), stack.toList())
    }

    @Test
    fun `GIVEN another key on top WHEN navigating THEN the key is added`() {
        val stack = NavBackStack<NavKey>(First)

        stack.navigateTo(NavigationModel(Second))

        assertEquals(listOf(First, Second), stack.toList())
    }

    @Test
    fun `GIVEN a restored stack on the root WHEN resuming THEN the screens above it stay`() {
        val stack = NavBackStack(First, Second)

        stack.resumeAt(First)

        assertEquals(listOf(First, Second), stack.toList())
    }

    @Test
    fun `GIVEN a stack on another root WHEN resuming THEN only the root stays`() {
        val stack = NavBackStack<NavKey>(Second)

        stack.resumeAt(First)

        assertEquals(listOf<NavKey>(First), stack.toList())
    }
}
