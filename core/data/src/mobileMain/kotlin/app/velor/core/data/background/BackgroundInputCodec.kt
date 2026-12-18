package app.velor.core.data.background

import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

internal object BackgroundInputCodec {
    private val serializer = MapSerializer(String.serializer(), String.serializer())

    fun encode(input: Map<String, String>): String? =
        input.takeIf { it.isNotEmpty() }?.let { Json.encodeToString(serializer, it) }

    fun decode(input: String?): Map<String, String> =
        input?.let { Json.decodeFromString(serializer, it) }.orEmpty()
}
