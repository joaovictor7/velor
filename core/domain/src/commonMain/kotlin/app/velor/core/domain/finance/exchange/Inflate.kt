package app.velor.core.domain.finance.exchange

internal class InflateException : Exception()

private const val MAX_BITS = 15
private const val MAX_LITERAL_CODES = 286
private const val MAX_DISTANCE_CODES = 30
private const val FIXED_LITERAL_CODES = 288

private val lengthBase = intArrayOf(
    3, 4, 5, 6, 7, 8, 9, 10, 11, 13, 15, 17, 19, 23, 27, 31, 35, 43, 51, 59, 67, 83, 99, 115, 131, 163, 195, 227, 258,
)
private val lengthExtra = intArrayOf(
    0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 5, 0,
)
private val distanceBase = intArrayOf(
    1, 2, 3, 4, 5, 7, 9, 13, 17, 25, 33, 49, 65, 97, 129, 193, 257, 385, 513, 769, 1025, 1537, 2049, 3073, 4097, 6145,
    8193, 12289, 16385, 24577,
)
private val distanceExtra = intArrayOf(
    0, 0, 0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9, 10, 10, 11, 11, 12, 12, 13, 13,
)
private val codeLengthOrder = intArrayOf(16, 17, 18, 0, 8, 7, 9, 6, 10, 5, 11, 4, 12, 3, 13, 2, 14, 1, 15)

private class Huffman(symbols: Int) {
    val count = IntArray(MAX_BITS + 1)
    val symbol = IntArray(symbols)

    fun build(lengths: IntArray, n: Int, offset: Int = 0): Int {
        count.fill(0)
        for (s in 0 until n) count[lengths[offset + s]]++
        if (count[0] == n) return 0
        var left = 1
        for (len in 1..MAX_BITS) {
            left = (left shl 1) - count[len]
            if (left < 0) return left
        }
        val offsets = IntArray(MAX_BITS + 2)
        for (len in 1 until MAX_BITS) offsets[len + 1] = offsets[len] + count[len]
        for (s in 0 until n) {
            val len = lengths[offset + s]
            if (len != 0) symbol[offsets[len]++] = s
        }
        return left
    }
}

private val fixedLiteral: Huffman by lazy {
    val lengths = IntArray(FIXED_LITERAL_CODES) {
        when {
            it < 144 -> 8
            it < 256 -> 9
            it < 280 -> 7
            else -> 8
        }
    }
    Huffman(FIXED_LITERAL_CODES).also { it.build(lengths, FIXED_LITERAL_CODES) }
}

private val fixedDistance: Huffman by lazy {
    Huffman(MAX_DISTANCE_CODES).also { it.build(IntArray(MAX_DISTANCE_CODES) { 5 }, MAX_DISTANCE_CODES) }
}

private class Inflater(val input: ByteArray, var position: Int, val end: Int, val limit: Int) {
    var bitBuffer = 0
    var bitCount = 0
    var out = ByteArray(minOf(maxOf(limit, 16), 1 shl 16))
    var size = 0

    fun bits(need: Int): Int {
        var value = bitBuffer
        while (bitCount < need) {
            if (position >= end) throw InflateException()
            value = value or ((input[position++].toInt() and 0xFF) shl bitCount)
            bitCount += 8
        }
        bitBuffer = value ushr need
        bitCount -= need
        return value and ((1 shl need) - 1)
    }

    fun put(byte: Int) {
        if (size >= limit) throw InflateException()
        if (size == out.size) out = out.copyOf(minOf(limit, out.size * 2))
        out[size++] = byte.toByte()
    }

    fun decode(h: Huffman): Int {
        var code = 0
        var first = 0
        var index = 0
        for (len in 1..MAX_BITS) {
            code = code or bits(1)
            val count = h.count[len]
            if (code - count < first) return h.symbol[index + (code - first)]
            index += count
            first += count
            first = first shl 1
            code = code shl 1
        }
        throw InflateException()
    }

    fun stored() {
        bitBuffer = 0
        bitCount = 0
        if (position + 4 > end) throw InflateException()
        val len = (input[position].toInt() and 0xFF) or ((input[position + 1].toInt() and 0xFF) shl 8)
        val inverse = (input[position + 2].toInt() and 0xFF) or ((input[position + 3].toInt() and 0xFF) shl 8)
        if (len != inverse.inv() and 0xFFFF) throw InflateException()
        position += 4
        if (position + len > end || size + len > limit) throw InflateException()
        repeat(len) { put(input[position + it].toInt()) }
        position += len
    }

    fun codes(literal: Huffman, distance: Huffman) {
        while (true) {
            val symbol = decode(literal)
            when {
                symbol < 256 -> put(symbol)
                symbol == 256 -> return
                else -> {
                    val lengthIndex = symbol - 257
                    if (lengthIndex >= 29) throw InflateException()
                    val length = lengthBase[lengthIndex] + bits(lengthExtra[lengthIndex])
                    val distanceSymbol = decode(distance)
                    if (distanceSymbol >= MAX_DISTANCE_CODES) throw InflateException()
                    val back = distanceBase[distanceSymbol] + bits(distanceExtra[distanceSymbol])
                    if (back > size) throw InflateException()
                    repeat(length) { put(out[size - back].toInt()) }
                }
            }
        }
    }

    fun dynamic() {
        val literalCodes = bits(5) + 257
        val distanceCodes = bits(5) + 1
        val lengthCodes = bits(4) + 4
        if (literalCodes > MAX_LITERAL_CODES || distanceCodes > MAX_DISTANCE_CODES) throw InflateException()
        val lengths = IntArray(literalCodes + distanceCodes)
        val order = IntArray(19)
        for (i in 0 until lengthCodes) order[codeLengthOrder[i]] = bits(3)
        val lengthHuffman = Huffman(19)
        if (lengthHuffman.build(order, 19) != 0) throw InflateException()
        var index = 0
        while (index < literalCodes + distanceCodes) {
            val symbol = decode(lengthHuffman)
            if (symbol < 16) {
                lengths[index++] = symbol
            } else {
                var previous = 0
                val times = when (symbol) {
                    16 -> {
                        if (index == 0) throw InflateException()
                        previous = lengths[index - 1]
                        3 + bits(2)
                    }
                    17 -> 3 + bits(3)
                    else -> 11 + bits(7)
                }
                if (index + times > literalCodes + distanceCodes) throw InflateException()
                repeat(times) { lengths[index++] = previous }
            }
        }
        if (lengths[256] == 0) throw InflateException()
        val literal = Huffman(literalCodes)
        val literalLeft = literal.build(lengths, literalCodes)
        if (literalLeft < 0 || (literalLeft > 0 && literalCodes - literal.count[0] != 1)) throw InflateException()
        val distance = Huffman(distanceCodes)
        val distanceLeft = distance.build(lengths, distanceCodes, literalCodes)
        if (distanceLeft < 0 || (distanceLeft > 0 && distanceCodes - distance.count[0] != 1)) throw InflateException()
        codes(literal, distance)
    }
}

/** Raw deflate stream of [input] in `start until end`; fails when the result would exceed [limit] bytes. */
internal fun inflate(input: ByteArray, start: Int, end: Int, limit: Int): ByteArray {
    val inflater = Inflater(input, start, end, limit)
    do {
        val last = inflater.bits(1)
        when (inflater.bits(2)) {
            0 -> inflater.stored()
            1 -> inflater.codes(fixedLiteral, fixedDistance)
            2 -> inflater.dynamic()
            else -> throw InflateException()
        }
    } while (last == 0)
    return inflater.out.copyOf(inflater.size)
}
