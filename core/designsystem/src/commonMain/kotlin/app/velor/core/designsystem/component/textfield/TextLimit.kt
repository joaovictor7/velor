package app.velor.core.designsystem.component.textfield

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer

/** Keeps what is typed within [maxLength] characters. */
fun textLimit(maxLength: Int): InputTransformation = TextLimit(maxLength)

private class TextLimit(private val maxLength: Int) : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        if (length > maxLength) replace(maxLength, length, "")
    }
}

/** Upper case on the first character that is not a space, never changing the length of the text. */
fun String.capitalizeFirst(): String {
    val first = indexOfFirst { !it.isWhitespace() }
    return if (first < 0) this else replaceRange(first, first + 1, this[first].titlecaseChar().toString())
}

internal fun String.upperCaseSameLength(): String = map { it.uppercaseChar() }.joinToString("")

/**
 * Shows the first letter in upper case and leaves the text as typed, because changing it while the keyboard is
 * composing duplicates it on the web; whoever saves the text applies [capitalizeFirst]. The text [keeping] is shown
 * as it is.
 */
fun capitalizeFirstLetter(keeping: () -> String? = { null }): OutputTransformation =
    CasingOutput({ it.capitalizeFirst() }, keeping)

/** [casing] must keep the length of the text, so the cursor stays among the same characters. */
internal class CasingOutput(
    private val casing: (String) -> String,
    private val keeping: () -> String?,
) : OutputTransformation {
    override fun TextFieldBuffer.transformOutput() {
        val typed = toString()
        if (typed == keeping()) return
        casing(typed).forEachIndexed { index, char ->
            if (char != typed[index]) replace(index, index + 1, char.toString())
        }
    }
}
