package app.velor.feature.transactions.navigation

import app.velor.core.router.navkey.transactions.TransactionEditNavKey
import app.velor.core.router.navkey.transactions.TransactionEntryKind
import app.velor.core.testing.finance.SequentialIdGenerator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class TransactionsLaunchNavGraphTest {

    private fun TransactionsLaunchNavGraph.editKey(kind: TransactionEntryKind) =
        launchNavKey(kind) as TransactionEditNavKey

    @Test
    fun `GIVEN storage available WHEN reading the launch key of each type THEN it opens a new entry of that type`() {
        val graph = TransactionsLaunchNavGraph(enabled = true, ids = SequentialIdGenerator())

        val keys = TransactionEntryKind.entries.map { it to graph.editKey(it) }

        keys.forEach { (kind, key) -> assertEquals(TransactionEditNavKey(kind = kind, entryId = key.entryId), key) }
        assertEquals(keys.size, keys.mapNotNull { it.second.entryId }.toSet().size)
    }

    @Test
    fun `GIVEN a key already read WHEN reading the same type again THEN the entry id is new`() {
        val graph = TransactionsLaunchNavGraph(enabled = true, ids = SequentialIdGenerator())

        val first = graph.editKey(TransactionEntryKind.EXPENSE).entryId
        val second = graph.editKey(TransactionEntryKind.EXPENSE).entryId

        assertNotEquals(first, second)
    }

    @Test
    fun `GIVEN no storage WHEN reading the launch keys THEN the action has nothing to open`() {
        val graph = TransactionsLaunchNavGraph(enabled = false, ids = SequentialIdGenerator())

        TransactionEntryKind.entries.forEach { assertNull(graph.launchNavKey(it)) }
    }
}
