package app.velor.feature.root.presentation.state

import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategyScope
import kotlin.test.Test
import kotlin.test.assertEquals

class RootTabSceneStrategyTest {

    private val strategy = RootTabSceneStrategy()

    private val start = entry("start")
    private val ledger = entry("ledger")
    private val accounts = entry("accounts")

    @Test
    fun `GIVEN several tabs in the stack WHEN calculating the scene THEN only the top one is shown with nothing behind`() {
        val scene = sceneOf(start, ledger, accounts)

        assertEquals(listOf(accounts), scene.entries)
        assertEquals(emptyList(), scene.previousEntries)
        assertEquals(accounts.contentKey, scene.key)
    }

    @Test
    fun `GIVEN the same top entry over different stacks WHEN calculating the scenes THEN they are equal`() {
        val first = sceneOf(start, ledger)
        val second = sceneOf(accounts, ledger)

        assertEquals(first, second)
        assertEquals(first.hashCode(), second.hashCode())
    }

    private fun entry(name: String) = NavEntry<NavKey>(Tab(name)) {}

    private fun sceneOf(vararg entries: NavEntry<NavKey>): Scene<NavKey> =
        with(strategy) { SceneStrategyScope<NavKey>().calculateScene(entries.toList()) }!!

    private data class Tab(val name: String) : NavKey
}
