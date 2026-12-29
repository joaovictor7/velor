package app.velor.core.domain.finance.sync

import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.transaction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Instant

class SyncPageMergeTest {

    private fun preference(currency: String, version: Long) =
        ServerPreference(currency, Instant.fromEpochMilliseconds(version), version)

    @Test
    fun `GIVEN the same id in two pages WHEN merged THEN the newest one is kept once`() {
        val pages = listOf(
            SyncPage(
                accounts = listOf(ServerRecord(account(id = "a"), null, 1), ServerRecord(account(id = "b"), null, 2)),
                transactions = listOf(ServerRecord(transaction(id = "t"), null, 3)),
                nextCursor = "3",
                hasMore = true,
            ),
            SyncPage(
                accounts = listOf(ServerRecord(account(id = "a"), Instant.fromEpochMilliseconds(9), 4)),
                transactions = listOf(ServerRecord(transaction(id = "t"), null, 5)),
                nextCursor = "5",
                hasMore = false,
            ),
        )

        val merged = pages.merged()

        assertEquals(listOf("a" to 4L, "b" to 2L), merged.accounts.map { it.value.id to it.version })
        assertEquals(Instant.fromEpochMilliseconds(9), merged.accounts.first().deletedAt)
        assertEquals(listOf(5L), merged.transactions.map { it.version })
    }

    @Test
    fun `GIVEN tags in several pages WHEN merged THEN every tag is kept in its newest version`() {
        val at = Instant.fromEpochMilliseconds(1)
        val pages = listOf(
            SyncPage(
                tags = listOf(
                    ServerRecord(Tag("a", "Trip", at, at), null, 1),
                    ServerRecord(Tag("b", "Work", at, at), null, 2),
                ),
                nextCursor = "2",
                hasMore = true,
            ),
            SyncPage(
                tags = listOf(ServerRecord(Tag("a", "Travel", at, at), null, 3)),
                nextCursor = "3",
                hasMore = false,
            ),
        )

        assertEquals(listOf("Travel" to 3L, "Work" to 2L), pages.merged().tags.map { it.value.name to it.version })
    }

    @Test
    fun `GIVEN preferences in some pages WHEN merged THEN the last one present and the final cursor are kept`() {
        val pages = listOf(
            SyncPage(preferences = preference("USD", 1), nextCursor = "1", hasMore = true),
            SyncPage(preferences = preference("EUR", 2), nextCursor = "2", hasMore = true),
            SyncPage(nextCursor = "7", hasMore = false),
        )

        val merged = pages.merged()

        assertEquals("EUR", merged.preferences?.principalCurrency)
        assertEquals("7", merged.nextCursor)
        assertFalse(merged.hasMore)
    }

    @Test
    fun `GIVEN no preferences in any page WHEN merged THEN there is none`() {
        assertNull(listOf(SyncPage(nextCursor = "1", hasMore = false)).merged().preferences)
    }
}
