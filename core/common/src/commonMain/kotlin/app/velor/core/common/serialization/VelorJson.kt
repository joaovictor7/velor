package app.velor.core.common.serialization

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json

/**
 * The only [Json] the app uses to read responses and stored data. Decoding failures carry no excerpt of the
 * input, so an exception message never holds part of a token or of a response body.
 */
@OptIn(ExperimentalSerializationApi::class)
val velorJson: Json = Json {
    ignoreUnknownKeys = true
    exceptionsWithDebugInfo = false
}
