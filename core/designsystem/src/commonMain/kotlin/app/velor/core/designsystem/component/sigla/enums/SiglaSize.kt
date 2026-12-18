package app.velor.core.designsystem.component.sigla.enums

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import app.velor.core.designsystem.theme.VelorTheme

enum class SiglaSize(
    internal val size: Dp,
    internal val radius: Dp,
    internal val fontSize: TextUnit,
) {
    Small(size = VelorTheme.sizing.controlXs, radius = VelorTheme.radius.small, fontSize = 12.sp),
    Regular(size = VelorTheme.sizing.controlSm, radius = VelorTheme.radius.medium, fontSize = 12.sp),
    Large(size = VelorTheme.sizing.controlLg, radius = VelorTheme.radius.large, fontSize = 17.sp)
}
