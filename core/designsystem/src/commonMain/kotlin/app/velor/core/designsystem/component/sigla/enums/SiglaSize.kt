package app.velor.core.designsystem.component.sigla.enums

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velor.core.designsystem.theme.VelorTheme

enum class SiglaSize(
    internal val size: Dp,
    internal val radius: Dp,
    internal val fontSize: TextUnit,
    internal val iconSize: Dp,
    internal val imagePadding: Dp = VelorTheme.spacing.xxs,
) {
    Tiny(
        size = VelorTheme.sizing.iconMd,
        radius = VelorTheme.radius.tiny,
        fontSize = 10.sp,
        iconSize = VelorTheme.sizing.iconSm,
        imagePadding = 0.dp,
    ),
    Small(
        size = VelorTheme.sizing.controlXs,
        radius = VelorTheme.radius.small,
        fontSize = 12.sp,
        iconSize = VelorTheme.sizing.iconSm,
    ),
    Regular(
        size = VelorTheme.sizing.controlSm,
        radius = VelorTheme.radius.medium,
        fontSize = 12.sp,
        iconSize = VelorTheme.sizing.iconMd,
    ),
    Medium(
        size = VelorTheme.sizing.controlMd,
        radius = VelorTheme.radius.medium,
        fontSize = 14.sp,
        iconSize = VelorTheme.sizing.iconLg,
    ),
    Large(
        size = VelorTheme.sizing.controlLg,
        radius = VelorTheme.radius.large,
        fontSize = 17.sp,
        iconSize = VelorTheme.sizing.iconXl,
    ),
}
