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

        assertEquals(listOf<NavKey>(Start, Ledger), stack)
    }

    @Test
    fun `GIVEN a visited tab WHEN selecting it again THEN it moves to the top without repeating`() {
        val stack = mutableListOf<NavKey>(Start)

        navigator.select(stack, Ledger)
        navigator.select(stack, Accounts)
        navigator.select(stack, Ledger)

        assertEquals(listOf<NavKey>(Start, Accounts, Ledger), stack)
    }

    @Test
    fun `GIVEN several visited tabs WHEN selecting the start tab THEN the other tabs stay in the stack`() {
        val stack = mutableListOf<NavKey>(Start, Ledger, Accounts)

        navigator.select(stack, Start)

        assertEquals(listOf<NavKey>(Ledger, Accounts, Start), stack)
    }

    @Test
    fun `GIVEN the current tab WHEN selecting it THEN nothing changes`() {
        val stack = mutableListOf<NavKey>(Start, Ledger)

        navigator.select(stack, Ledger)

        assertEquals(listOf<NavKey>(Start, Ledger), stack)
    }

    @Test
    fun `GIVEN another tab on top WHEN going back THEN the home tab is selected`() {
        val stack = mutableListOf<NavKey>(Start, Ledger, Accounts)

        navigator.back(stack, Start)

        assertEquals(listOf<NavKey>(Ledger, Accounts, Start), stack)
    }

    @Test
    fun `GIVEN the home tab on top WHEN going back THEN the stack stays for the system to leave the app`() {
        val stack = mutableListOf<NavKey>(Ledger, Start)

        navigator.back(stack, Start)

        assertEquals(listOf<NavKey>(Ledger, Start), stack)
    }

    @Test
    fun `GIVEN the home entry under another tab WHEN asking what is behind THEN only the home entry comes back`() {
        val entries = listOf("home", "ledger", "accounts")

        assertEquals(listOf("home"), navigator.previousOf(entries) { it == "home" })
    }

    @Test
    fun `GIVEN the home entry on top WHEN asking what is behind THEN nothing is behind it`() {
        assertEquals(emptyList(), navigator.previousOf(listOf("ledger", "home")) { it == "home" })
    }

    @Test
    fun `GIVEN no home entry or no entries WHEN asking what is behind THEN nothing is behind`() {
        assertEquals(emptyList(), navigator.previousOf(listOf("ledger", "accounts")) { it == "home" })
        assertEquals(emptyList(), navigator.previousOf(emptyList<String>()) { it == "home" })
    }
}
