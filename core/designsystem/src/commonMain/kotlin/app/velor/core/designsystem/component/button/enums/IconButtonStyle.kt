package app.velor.core.designsystem.component.button.enums

import androidx.compose.ui.unit.Dp
import app.velor.core.designsystem.theme.Radius

enum class IconButtonStyle(internal val radius: Dp) {
    Outlined(Radius.large),
    Filled(Radius.medium)
}
