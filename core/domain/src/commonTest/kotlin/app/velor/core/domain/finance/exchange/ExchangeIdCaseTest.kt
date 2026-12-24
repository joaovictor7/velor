package app.velor.core.domain.finance.exchange

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ExchangeIdCaseTest {

    private val idColumns = setOf("id", "account_id", "counter_account_id", "category_id", "series_id")

    private fun upperCaseIds(zip: ByteArray) = rebuild(zip) { _, rows ->
        val header = rows.first()
        renderCsv(
            listOf(header) + rows.drop(1).map { cells ->
                cells.mapIndexed { index, cell -> if (header[index] in idColumns) cell.uppercase() else cell }
            },
        )
    }

    private suspend fun MemoryStore.import(bytes: ByteArray) {
        apply().invoke(prepare().invoke(bytes))
    }

    @Test
    fun upperCaseIdsKeepTheLinksAndDoNotDuplicate() = runTest {
        val source = MemoryStore().also { it.load(sampleSnapshot()) }
        val bytes = upperCaseIds(source.exportData().bytes)
        val target = MemoryStore()

        target.import(bytes)
        assertSameLive(source.snapshot(), target.snapshot())

        source.import(bytes)
        assertEquals(sampleSnapshot().accounts.size, source.accounts.size)
        assertEquals(sampleSnapshot().categories.size, source.categories.size)
        assertEquals(sampleSnapshot().series.size, source.series.size)
        assertEquals(sampleSnapshot().transactions.size, source.transactions.size)
    }
}
