package app.velor.core.designsystem.component.textfield.enums

import androidx.compose.ui.unit.Dp
import app.velor.core.designsystem.theme.VelorTheme

enum class TextFieldSize(internal val height: Dp) {
    Small(VelorTheme.sizing.controlSm),
    Medium(VelorTheme.sizing.controlMd),
    Large(VelorTheme.sizing.controlLg)
}
