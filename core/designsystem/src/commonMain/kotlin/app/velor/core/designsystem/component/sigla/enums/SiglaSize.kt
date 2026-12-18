package app.velor.core.designsystem.component.sigla.enums

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velor.core.designsystem.theme.Radius

enum class SiglaSize(
    internal val size: Dp,
    internal val radius: Dp,
    internal val fontSize: TextUnit,
) {
    Small(size = 30.dp, radius = Radius.small, fontSize = 12.sp),
    Regular(size = 36.dp, radius = 11.dp, fontSize = 12.sp),
    Large(size = 56.dp, radius = Radius.extraLarge, fontSize = 17.sp)
}
