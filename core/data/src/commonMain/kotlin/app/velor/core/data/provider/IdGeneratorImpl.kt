package app.velor.core.data.provider

import app.velor.core.domain.finance.provider.IdGenerator
import kotlinx.datetime.YearMonth
import okio.Buffer
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
internal class IdGeneratorImpl : IdGenerator {

    override fun newId(): String = Uuid.generateV7().toString()

    override fun categoryId(systemKey: String): String = nameBasedId("category:$systemKey")

    override fun occurrenceId(seriesId: String, month: YearMonth): String = nameBasedId("occurrence:$seriesId:$month")

    private fun nameBasedId(name: String): String {
        val digest = Buffer().write(NAMESPACE.toByteArray()).writeUtf8(name).sha1().toByteArray()
        val bytes = digest.copyOf(Uuid.SIZE_BYTES)
        bytes[VERSION_BYTE] = ((bytes[VERSION_BYTE].toInt() and LOW_NIBBLE) or VERSION_5).toByte()
        bytes[VARIANT_BYTE] = ((bytes[VARIANT_BYTE].toInt() and LOW_SIX_BITS) or VARIANT_RFC_4122).toByte()
        return Uuid.fromByteArray(bytes).toString()
    }

    private companion object {
        val NAMESPACE = Uuid.parse("5d3c8a52-7f1e-4b6a-9c2d-1e8f0a4b7c63")
        const val VERSION_BYTE = 6
        const val VARIANT_BYTE = 8
        const val LOW_NIBBLE = 0x0f
        const val LOW_SIX_BITS = 0x3f
        const val VERSION_5 = 0x50
        const val VARIANT_RFC_4122 = 0x80
    }
}
