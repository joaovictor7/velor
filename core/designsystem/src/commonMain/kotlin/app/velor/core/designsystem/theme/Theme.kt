package app.velor.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import app.velor.core.designsystem.composition.LocalAppTheme
import app.velor.core.designsystem.composition.LocalVelorColors
import app.velor.core.designsystem.composition.LocalReduceMotion
import app.velor.core.designsystem.composition.LocalVelorTypography
import app.velor.core.designsystem.composition.rememberSystemReduceMotion
import app.velor.core.designsystem.dimension.Sizing
import app.velor.core.designsystem.dimension.Spacing
import app.velor.core.designsystem.extension.isDarkMode
import app.velor.core.domain.enums.Theme

object VelorTheme {
    val colors: VelorColors
        @Composable @ReadOnlyComposable get() = LocalVelorColors.current
    val typography: VelorTypography
        @Composable @ReadOnlyComposable get() = LocalVelorTypography.current
    val spacing: Spacing get() = Spacing
    val sizing: Sizing get() = Sizing
    val radius: Radius get() = Radius
    val stroke: Stroke get() = Stroke
    val elevation: Elevation get() = Elevation
}

@Suppress("UNUSED_PARAMETER")
@Composable
fun VelorTheme(
    theme: Theme = Theme.AUTO,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = theme.isDarkMode
    val colors = if (darkTheme) DarkVelorColors else LightVelorColors
    val typography = rememberVelorTypography()
    CompositionLocalProvider(
        LocalAppTheme provides theme,
        LocalVelorColors provides colors,
        LocalVelorTypography provides typography,
        LocalReduceMotion provides rememberSystemReduceMotion(),
    ) {
        MaterialTheme(
            colorScheme = colors.toColorScheme(darkTheme),
            typography = typography.toMaterialTypography(),
            content = {
                Surface(
                    color = colors.bg,
                    contentColor = colors.ink,
                    content = content,
                )
            }
        )
    }
}
