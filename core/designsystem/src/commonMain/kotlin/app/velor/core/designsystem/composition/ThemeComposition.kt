package app.velor.core.designsystem.composition

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import app.velor.core.designsystem.component.skeleton.ShimmerState
import app.velor.core.designsystem.theme.LightVelorColors
import app.velor.core.designsystem.theme.VelorColors
import app.velor.core.designsystem.theme.VelorTypography
import app.velor.core.domain.enums.Theme

val LocalAppTheme = compositionLocalOf { Theme.AUTO }
val LocalVelorColors = staticCompositionLocalOf<VelorColors> { LightVelorColors }
val LocalVelorTypography = staticCompositionLocalOf { VelorTypography() }
internal val LocalShimmer = staticCompositionLocalOf<ShimmerState?> { null }
