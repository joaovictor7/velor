package app.velor.core.router.extension

import app.velor.core.router.navkey.transactions.TransactionDetailNavKey
import app.velor.core.router.navkey.tags.TagReportNavKey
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

    @Test
    fun `GIVEN the key right below the top WHEN replacing the top with it THEN it is in the stack only once`() {
        val stack = NavBackStack(TagReportNavKey("x"), TransactionDetailNavKey("e1"))

        stack.navigateTo(NavigationModel(TagReportNavKey("x"), NavigationMode.REMOVE_CURRENT_SCREEN))

        assertEquals(listOf<NavKey>(TagReportNavKey("x")), stack.toList())
    }

    @Test
    fun `GIVEN one report of a tag WHEN removing it THEN the screens around it stay`() {
        val stack = NavBackStack<NavKey>(First, TagReportNavKey("x"), Second)

        stack.removeAboveRoot(TagReportNavKey("x"))

        assertEquals(listOf<NavKey>(First, Second), stack.toList())
    }

    @Test
    fun `GIVEN a report repeated in the stack WHEN removing it THEN none is left`() {
        val stack = NavBackStack<NavKey>(First, TagReportNavKey("x"), TagReportNavKey("x"))

        stack.removeAboveRoot(TagReportNavKey("x"))

        assertEquals(listOf<NavKey>(First), stack.toList())
    }

    @Test
    fun `GIVEN reports of two tags WHEN removing one tag THEN the other reports stay`() {
        val stack = NavBackStack(
            First,
            TagReportNavKey("x"),
            TagReportNavKey("y"),
            TagReportNavKey("x"),
            Second,
        )

        stack.removeAboveRoot(TagReportNavKey("x"))

        assertEquals(listOf<NavKey>(First, TagReportNavKey("y"), Second), stack.toList())
    }

    @Test
    fun `GIVEN no report of the tag WHEN removing it THEN the stack does not change`() {
        val stack = NavBackStack<NavKey>(First, Second)

        stack.removeAboveRoot(TagReportNavKey("x"))

        assertEquals(listOf<NavKey>(First, Second), stack.toList())
    }

    @Test
    fun `GIVEN the key as the root WHEN removing it THEN the root stays`() {
        val stack = NavBackStack<NavKey>(TagReportNavKey("x"), TagReportNavKey("x"))

        stack.removeAboveRoot(TagReportNavKey("x"))

        assertEquals(listOf<NavKey>(TagReportNavKey("x")), stack.toList())
    }

    @Test
    fun `GIVEN reports between equal screens WHEN removing them THEN the neighbors merge`() {
        val stack = NavBackStack<NavKey>(
            First,
            Second,
            TagReportNavKey("x"),
            Second,
            TagReportNavKey("x"),
        )

        stack.removeAboveRoot(TagReportNavKey("x"))

        assertEquals(listOf<NavKey>(First, Second), stack.toList())
    }

    @Test
    fun `GIVEN a repetition away from the removal WHEN removing THEN it stays`() {
        val stack = NavBackStack<NavKey>(First, Second, Second, First, TagReportNavKey("x"))

        stack.removeAboveRoot(TagReportNavKey("x"))

        assertEquals(listOf<NavKey>(First, Second, Second, First), stack.toList())
    }
}
