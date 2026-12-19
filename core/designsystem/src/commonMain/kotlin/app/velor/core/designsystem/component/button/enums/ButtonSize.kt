package app.velor.core.designsystem.component.button.enums

import androidx.compose.ui.unit.Dp
import app.velor.core.designsystem.theme.VelorTheme

enum class ButtonSize(
    internal val height: Dp,
    internal val radius: Dp,
    internal val horizontalPadding: Dp,
) {
    Large(
        height = VelorTheme.sizing.controlLg,
        radius = VelorTheme.radius.large,
        horizontalPadding = VelorTheme.spacing.md,
    ),
    Medium(
        height = VelorTheme.sizing.controlMd,
        radius = VelorTheme.radius.large,
        horizontalPadding = VelorTheme.spacing.md,
    ),
}
