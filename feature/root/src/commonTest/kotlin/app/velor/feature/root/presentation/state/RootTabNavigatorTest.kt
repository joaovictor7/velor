package app.velor.feature.root.presentation.state

import androidx.navigation3.runtime.NavKey
import kotlin.test.Test
import kotlin.test.assertEquals

class RootTabNavigatorTest {

    private data object Start : NavKey
    private data object Ledger : NavKey
    private data object Accounts : NavKey

    private val navigator = RootTabNavigator()

    @Test
    fun `GIVEN the start tab WHEN selecting another tab THEN it goes on top`() {
        val stack = mutableListOf<NavKey>(Start)

        navigator.select(stack, Ledger)

        assertEquals(listOf(Start, Ledger), stack)
    }

    @Test
    fun `GIVEN a visited tab WHEN selecting it again THEN it moves to the top without repeating`() {
        val stack = mutableListOf<NavKey>(Start)

        navigator.select(stack, Ledger)
        navigator.select(stack, Accounts)
        navigator.select(stack, Ledger)

        assertEquals(listOf(Start, Accounts, Ledger), stack)
    }

    @Test
    fun `GIVEN several visited tabs WHEN selecting the start tab THEN the other tabs stay in the stack`() {
        val stack = mutableListOf(Start, Ledger, Accounts)

        navigator.select(stack, Start)

        assertEquals(listOf(Ledger, Accounts, Start), stack)
    }

    @Test
    fun `GIVEN the current tab WHEN selecting it THEN nothing changes`() {
        val stack = mutableListOf(Start, Ledger)

        navigator.select(stack, Ledger)

        assertEquals(listOf(Start, Ledger), stack)
    }
}
