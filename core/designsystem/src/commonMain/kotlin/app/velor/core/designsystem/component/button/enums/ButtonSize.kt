package app.velor.core.designsystem.component.button.enums

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.theme.Radius

enum class ButtonSize(
    internal val height: Dp,
    internal val radius: Dp,
    internal val horizontalPadding: Dp,
) {
    Large(height = 54.dp, radius = Radius.extraLarge, horizontalPadding = 20.dp),
    Medium(height = 44.dp, radius = Radius.large, horizontalPadding = 16.dp)
}
