package app.velor.core.data.background

import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import app.velor.core.common.serialization.velorJson

internal object BackgroundInputCodec {
    private val serializer = MapSerializer(String.serializer(), String.serializer())

    fun encode(input: Map<String, String>): String? =
        input.takeIf { it.isNotEmpty() }?.let { velorJson.encodeToString(serializer, it) }

    fun decode(input: String?): Map<String, String> =
        input?.let { velorJson.decodeFromString(serializer, it) }.orEmpty()
}
