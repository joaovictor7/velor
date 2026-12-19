package app.velor.core.domain.finance.exchange

internal class ZipFailure(val reason: ImportIssueReason) : Exception(reason.name)

internal class ZipContents(val files: Map<ExchangeFile, ByteArray>, val ignoredEntries: Int)

private const val LOCAL_SIGNATURE = 0x04034b50
private const val CENTRAL_SIGNATURE = 0x02014b50
private const val END_SIGNATURE = 0x06054b50
private const val END_SIZE = 22
private const val MAX_COMMENT = 0xFFFF
private const val ZIP64_MARKER = 0xFFFFFFFFL

private val crcTable = IntArray(256) { n ->
    var c = n
    repeat(8) { c = if (c and 1 != 0) (c ushr 1) xor 0xEDB88320.toInt() else c ushr 1 }
    c
}

internal fun crc32(bytes: ByteArray, start: Int = 0, end: Int = bytes.size): Int {
    var c = -1
    for (i in start until end) c = crcTable[(c xor bytes[i].toInt()) and 0xFF] xor (c ushr 8)
    return c.inv()
}

private fun ByteArray.u16(at: Int) = (this[at].toInt() and 0xFF) or ((this[at + 1].toInt() and 0xFF) shl 8)

private fun ByteArray.u32(at: Int): Long = (u16(at).toLong()) or (u16(at + 2).toLong() shl 16)

private fun ByteArray.i32(at: Int): Int = u32(at).toInt()

private class CentralEntry(
    val name: String,
    val method: Int,
    val crc: Int,
    val compressedSize: Int,
    val size: Int,
    val localOffset: Int,
)

/**
 * Reads the entries of [bytes] that are the exchange files, matched by the last segment of the entry name, ignoring
 * case. Nothing touches the file system and no entry name is used as a path. Entries are never inflated beyond the
 * size their header declares, and the sum of declared sizes is limited, so a lying header cannot build a large buffer.
 */
internal fun readExchangeZip(bytes: ByteArray): ZipContents {
    val entries = centralDirectory(bytes)
    var declared = 0L
    for (entry in entries) declared += entry.size
    if (declared > FinanceExchange.MAX_CONTENT_BYTES) throw ZipFailure(ImportIssueReason.ContentTooLarge)
    val found = HashMap<ExchangeFile, ByteArray>()
    var ignored = 0
    for (entry in entries) {
        val base = entry.name.substringAfterLast('/').substringAfterLast('\\')
        val target = ExchangeFile.entries.firstOrNull { it.entryName.equals(base, ignoreCase = true) }
        if (target == null || entry.name.endsWith("/")) {
            ignored++
            continue
        }
        if (target in found) throw ZipFailure(ImportIssueReason.DuplicateFile)
        found[target] = content(bytes, entry)
    }
    return ZipContents(found, ignored)
}

private fun centralDirectory(bytes: ByteArray): List<CentralEntry> {
    val end = findEnd(bytes)
    val disk = bytes.u16(end + 4)
    val directoryDisk = bytes.u16(end + 6)
    val total = bytes.u16(end + 10)
    val directorySize = bytes.u32(end + 12)
    val directoryOffset = bytes.u32(end + 16)
    if (disk != 0 || directoryDisk != 0) throw ZipFailure(ImportIssueReason.ZipUnsupported)
    if (total == 0xFFFF || directorySize == ZIP64_MARKER || directoryOffset == ZIP64_MARKER) {
        throw ZipFailure(ImportIssueReason.ZipUnsupported)
    }
    if (total > FinanceExchange.MAX_ENTRIES) throw ZipFailure(ImportIssueReason.TooManyEntries)
    if (directoryOffset + directorySize > end) throw ZipFailure(ImportIssueReason.ZipCorrupt)
    var cursor = directoryOffset.toInt()
    val entries = ArrayList<CentralEntry>(total)
    repeat(total) {
        if (cursor + 46 > end || bytes.i32(cursor) != CENTRAL_SIGNATURE) throw ZipFailure(ImportIssueReason.ZipCorrupt)
        val flags = bytes.u16(cursor + 8)
        val method = bytes.u16(cursor + 10)
        val compressed = bytes.u32(cursor + 20)
        val size = bytes.u32(cursor + 24)
        val nameLength = bytes.u16(cursor + 28)
        val extraLength = bytes.u16(cursor + 30)
        val commentLength = bytes.u16(cursor + 32)
        val offset = bytes.u32(cursor + 42)
        val next = cursor + 46 + nameLength + extraLength + commentLength
        if (next > end) throw ZipFailure(ImportIssueReason.ZipCorrupt)
        if (flags and 1 != 0) throw ZipFailure(ImportIssueReason.ZipEncrypted)
        if (compressed == ZIP64_MARKER || size == ZIP64_MARKER || offset == ZIP64_MARKER) {
            throw ZipFailure(ImportIssueReason.ZipUnsupported)
        }
        if (size > Int.MAX_VALUE || compressed > Int.MAX_VALUE || offset > Int.MAX_VALUE) {
            throw ZipFailure(ImportIssueReason.ZipCorrupt)
        }
        entries += CentralEntry(
            name = bytes.decodeToString(cursor + 46, cursor + 46 + nameLength),
            method = method,
            crc = bytes.i32(cursor + 16),
            compressedSize = compressed.toInt(),
            size = size.toInt(),
            localOffset = offset.toInt(),
        )
        cursor = next
    }
    return entries
}

private fun findEnd(bytes: ByteArray): Int {
    if (bytes.size < END_SIZE) throw ZipFailure(ImportIssueReason.NotAZip)
    val lowest = maxOf(0, bytes.size - END_SIZE - MAX_COMMENT)
    var at = bytes.size - END_SIZE
    while (at >= lowest) {
        if (bytes.i32(at) == END_SIGNATURE && at + END_SIZE + bytes.u16(at + 20) <= bytes.size) return at
        at--
    }
    throw ZipFailure(ImportIssueReason.NotAZip)
}

private fun content(bytes: ByteArray, entry: CentralEntry): ByteArray {
    val header = entry.localOffset
    if (header + 30 > bytes.size || bytes.i32(header) != LOCAL_SIGNATURE) throw ZipFailure(ImportIssueReason.ZipCorrupt)
    val start = header + 30 + bytes.u16(header + 26) + bytes.u16(header + 28)
    val end = start.toLong() + entry.compressedSize
    if (end > bytes.size) throw ZipFailure(ImportIssueReason.ZipCorrupt)
    val data = when (entry.method) {
        0 -> {
            if (entry.compressedSize != entry.size) throw ZipFailure(ImportIssueReason.ZipCorrupt)
            bytes.copyOfRange(start, end.toInt())
        }
        8 -> try {
            inflate(bytes, start, end.toInt(), entry.size)
        } catch (_: InflateException) {
            throw ZipFailure(ImportIssueReason.ZipCorrupt)
        }
        else -> throw ZipFailure(ImportIssueReason.ZipUnsupported)
    }
    if (data.size != entry.size || crc32(data) != entry.crc) throw ZipFailure(ImportIssueReason.ZipCorrupt)
    return data
}

private class ByteSink {
    var buffer = ByteArray(1024)
    var size = 0

    private fun ensure(extra: Int) {
        if (size + extra > buffer.size) buffer = buffer.copyOf(maxOf(buffer.size * 2, size + extra))
    }

    fun u16(value: Int) {
        ensure(2)
        buffer[size++] = value.toByte()
        buffer[size++] = (value ushr 8).toByte()
    }

    fun u32(value: Int) {
        u16(value and 0xFFFF)
        u16(value ushr 16)
    }

    fun bytes(value: ByteArray) {
        ensure(value.size)
        value.copyInto(buffer, size)
        size += value.size
    }

    fun toByteArray() = buffer.copyOf(size)
}

private const val DOS_DATE_1980 = 0x0021
private const val UTF8_FLAG = 0x0800

/** A zip with every entry stored without compression, with a fixed time stamp so the same data gives the same bytes. */
internal fun writeZip(entries: List<Pair<String, ByteArray>>): ByteArray {
    val out = ByteSink()
    val offsets = ArrayList<Int>(entries.size)
    for ((name, data) in entries) {
        offsets += out.size
        val nameBytes = name.encodeToByteArray()
        out.u32(LOCAL_SIGNATURE)
        out.u16(10)
        out.u16(UTF8_FLAG)
        out.u16(0)
        out.u16(0)
        out.u16(DOS_DATE_1980)
        out.u32(crc32(data))
        out.u32(data.size)
        out.u32(data.size)
        out.u16(nameBytes.size)
        out.u16(0)
        out.bytes(nameBytes)
        out.bytes(data)
    }
    val directoryStart = out.size
    entries.forEachIndexed { index, (name, data) ->
        val nameBytes = name.encodeToByteArray()
        out.u32(CENTRAL_SIGNATURE)
        out.u16(20)
        out.u16(10)
        out.u16(UTF8_FLAG)
        out.u16(0)
        out.u16(0)
        out.u16(DOS_DATE_1980)
        out.u32(crc32(data))
        out.u32(data.size)
        out.u32(data.size)
        out.u16(nameBytes.size)
        out.u16(0)
        out.u16(0)
        out.u16(0)
        out.u16(0)
        out.u32(0)
        out.u32(offsets[index])
        out.bytes(nameBytes)
    }
    val directorySize = out.size - directoryStart
    out.u32(END_SIGNATURE)
    out.u16(0)
    out.u16(0)
    out.u16(entries.size)
    out.u16(entries.size)
    out.u32(directorySize)
    out.u32(directoryStart)
    out.u16(0)
    return out.toByteArray()
}
