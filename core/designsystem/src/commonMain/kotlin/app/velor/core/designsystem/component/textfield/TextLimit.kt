package app.velor.core.designsystem.component.textfield

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer

/** Keeps what is typed within [maxLength] characters, in upper case when [upperCase], so the field never shows more. */
fun textLimit(maxLength: Int, upperCase: Boolean = false): InputTransformation = TextLimit(maxLength, upperCase)

private class TextLimit(private val maxLength: Int, private val upperCase: Boolean) : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        val typed = toString()
        val limited = (if (upperCase) typed.uppercase() else typed).take(maxLength)
        if (limited != typed) replace(0, length, limited)
    }
}

/** Keeps only digits, at most [maxLength] of them, so the field never shows anything else. */
fun digitsLimit(maxLength: Int): InputTransformation = DigitsLimit(maxLength)

private class DigitsLimit(private val maxLength: Int) : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        val typed = toString()
        val digits = typed.filter { it.isDigit() }.take(maxLength)
        if (digits != typed) replace(0, length, digits)
    }
}
