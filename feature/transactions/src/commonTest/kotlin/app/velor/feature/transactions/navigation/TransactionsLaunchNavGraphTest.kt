package app.velor.feature.transactions.navigation

import app.velor.core.router.navkey.transactions.TransactionEditNavKey
import app.velor.core.router.navkey.transactions.TransactionEntryKind
import app.velor.core.testing.finance.SequentialIdGenerator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TransactionsLaunchNavGraphTest {

    private fun TransactionsLaunchNavGraph.editKeys() = launchNavKeys.mapValues { it.value as TransactionEditNavKey }

    @Test
    fun `GIVEN storage available WHEN reading the launch keys THEN there is a new entry of each type`() {
        val keys = TransactionsLaunchNavGraph(enabled = true, ids = SequentialIdGenerator()).editKeys()

        assertEquals(TransactionEntryKind.entries.toSet(), keys.keys)
        keys.forEach { (kind, key) -> assertEquals(TransactionEditNavKey(kind = kind, entryId = key.entryId), key) }
        assertEquals(keys.size, keys.values.mapNotNull { it.entryId }.toSet().size)
    }

    @Test
    fun `GIVEN keys already read WHEN reading again THEN every entry id is new`() {
        val graph = TransactionsLaunchNavGraph(enabled = true, ids = SequentialIdGenerator())

        val first = graph.editKeys().values.map { it.entryId }
        val second = graph.editKeys().values.map { it.entryId }

        assertTrue(first.intersect(second.toSet()).isEmpty(), "repeated ids: $first $second")
    }

    @Test
    fun `GIVEN no storage WHEN reading the launch keys THEN the action has nothing to open`() {
        val graph = TransactionsLaunchNavGraph(enabled = false, ids = SequentialIdGenerator())

        assertTrue(graph.launchNavKeys.isEmpty())
    }
}
