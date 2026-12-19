package app.velor.core.domain.finance.exchange

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ZipTest {

    private fun reason(block: () -> Unit) = assertFailsWith<ZipFailure> { block() }.reason

    private fun zipOfFiles() =
        writeZip(ExchangeFile.entries.map { it.entryName to sampleCsv(it.name, 4).encodeToByteArray() })

    private fun centralOffset(zip: ByteArray): Int {
        var at = zip.size - 22
        while (zip[at] != 0x50.toByte() || zip[at + 1] != 0x4b.toByte() || zip[at + 2] != 5.toByte()) at--
        return (zip[at + 16].toInt() and 0xFF) or ((zip[at + 17].toInt() and 0xFF) shl 8) or
            ((zip[at + 18].toInt() and 0xFF) shl 16) or ((zip[at + 19].toInt() and 0xFF) shl 24)
    }

    private fun patch(zip: ByteArray, at: Int, vararg values: Int) = zip.copyOf().also { copy ->
        values.forEachIndexed { index, value -> copy[at + index] = value.toByte() }
    }

    @Test
    fun writtenZipReadsBackExactlyAndIsDeterministic() {
        val zip = zipOfFiles()
        val read = readExchangeZip(zip)
        ExchangeFile.entries.forEach {
            assertContentEquals(sampleCsv(it.name, 4).encodeToByteArray(), read.files.getValue(it))
        }
        assertEquals(0, read.ignoredEntries)
        assertContentEquals(zip, zipOfFiles())
    }

    @Test
    fun readsDeflatedEntriesWithPathsCaseAndJunk() {
        val read = readExchangeZip(hexBytes(DEFLATED_ZIP_HEX))
        assertEquals(sampleCsv("a", 60), read.files.getValue(ExchangeFile.ACCOUNTS).decodeToString())
        assertEquals(sampleCsv("c", 3), read.files.getValue(ExchangeFile.CATEGORIES).decodeToString())
        assertEquals(sampleCsv("t", 5), read.files.getValue(ExchangeFile.TRANSACTIONS).decodeToString())
        assertEquals(sampleCsv("r", 40), read.files.getValue(ExchangeFile.SERIES).decodeToString())
        assertEquals(2, read.ignoredEntries)
    }

    @Test
    fun notAZipAndTruncatedAreRejected() {
        assertEquals(ImportIssueReason.NotAZip, reason { readExchangeZip(ByteArray(0)) })
        val text = "plain text, not a zip file at all".encodeToByteArray()
        assertEquals(ImportIssueReason.NotAZip, reason { readExchangeZip(text) })
        val zip = zipOfFiles()
        assertEquals(ImportIssueReason.NotAZip, reason { readExchangeZip(zip.copyOf(zip.size - 10)) })
    }

    @Test
    fun encryptedEntryIsRejected() {
        val zip = zipOfFiles()
        val at = centralOffset(zip) + 8
        assertEquals(ImportIssueReason.ZipEncrypted, reason { readExchangeZip(patch(zip, at, 0x01, 0x08)) })
    }

    @Test
    fun corruptedContentFailsTheCrc() {
        val zip = zipOfFiles()
        val broken = zip.copyOf().also { it[60] = (it[60] + 1).toByte() }
        assertEquals(ImportIssueReason.ZipCorrupt, reason { readExchangeZip(broken) })
    }

    @Test
    fun declaredSizeAboveTheLimitIsRejectedBeforeInflating() {
        val zip = zipOfFiles()
        val at = centralOffset(zip) + 24
        val huge = patch(zip, at, 0, 0, 0, 0x04)
        assertEquals(ImportIssueReason.ContentTooLarge, reason { readExchangeZip(huge) })
    }

    @Test
    fun lyingHeaderCannotInflateBeyondTheDeclaredSize() {
        val bomb = repeatedZeros(40 * 1024 * 1024)
        val zip = writeZip(listOf("contas.csv" to bomb))
        val central = centralOffset(zip)
        val lying = patch(patch(zip, central + 10, 8), central + 24, 100, 0, 0, 0)
        assertEquals(ImportIssueReason.ZipCorrupt, reason { readExchangeZip(lying) })
        val honest = patch(patch(zip, central + 10, 8), central + 24, 0, 0, 0, 0x03)
        assertEquals(ImportIssueReason.ContentTooLarge, reason { readExchangeZip(honest) })
    }

    @Test
    fun tooManyEntriesAndDuplicatesAreRejected() {
        val many = writeZip(List(FinanceExchange.MAX_ENTRIES + 1) { "f$it.txt" to ByteArray(1) })
        assertEquals(ImportIssueReason.TooManyEntries, reason { readExchangeZip(many) })
        val duplicate = writeZip(listOf("contas.csv" to ByteArray(1), "x/CONTAS.csv" to ByteArray(1)))
        assertEquals(ImportIssueReason.DuplicateFile, reason { readExchangeZip(duplicate) })
    }

    @Test
    fun entryNamesWithPathsNeverEscapeAnywhere() {
        val zip = writeZip(
            listOf(
                "../../etc/contas.csv" to "format\r\n".encodeToByteArray(),
                "/abs/\\win\\repeticoes.csv" to ByteArray(0),
            ),
        )
        val read = readExchangeZip(zip)
        assertEquals(setOf(ExchangeFile.ACCOUNTS, ExchangeFile.SERIES), read.files.keys)
    }

    private fun repeatedZeros(count: Int): ByteArray {
        val bits = ArrayList<Int>()
        fun put(value: Int, width: Int, msbFirst: Boolean) {
            val order = if (msbFirst) (width - 1 downTo 0) else (0 until width)
            for (i in order) bits += (value shr i) and 1
        }
        put(1, 1, false)
        put(1, 2, false)
        put(0x30, 8, true)
        var produced = 1
        while (produced < count) {
            if (count - produced >= 258) {
                put(0xC5, 8, true)
                put(0, 5, true)
                produced += 258
            } else {
                put(0x30, 8, true)
                produced += 1
            }
        }
        put(0, 7, true)
        val out = ByteArray((bits.size + 7) / 8)
        bits.forEachIndexed { index, bit ->
            if (bit == 1) out[index / 8] = (out[index / 8].toInt() or (1 shl (index % 8))).toByte()
        }
        return out
    }
}
