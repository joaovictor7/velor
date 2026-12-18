package app.velor.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

@Immutable
class VelorColors(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val primary: Color,
    val onPrimary: Color,
    val hero: Color,
    val heroMuted: Color,
    val onHero: Color,
    val heroIncome: Color,
    val heroExpense: Color,
    val inverseAccent: Color,
    val accent: Color,
    val income: Color,
    val expense: Color,
    val shimmerBase: Color,
    val shimmerHighlight: Color,
    val shimmerBaseOnHero: Color,
    val shimmerHighlightOnHero: Color,
)

val LightVelorColors = VelorColors(
    bg = Color(0xFFF2F4F7),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFE7EBF1),
    ink = Color(0xFF0A1628),
    muted = Color(0xFF56627A),
    line = Color(0xFFDCE1E9),
    primary = Color(0xFF0B2545),
    onPrimary = Color(0xFFFFFFFF),
    hero = Color(0xFF0B2545),
    heroMuted = Color(0xFFA9B8D4),
    onHero = Color(0xFFFFFFFF),
    heroIncome = Color(0xFF5FD6AA),
    heroExpense = Color(0xFFFF9E80),
    inverseAccent = Color(0xFF9DB8FF),
    accent = Color(0xFF2F58D0),
    income = Color(0xFF147D5C),
    expense = Color(0xFFC2461F),
    shimmerBase = Color(0xFFE7EBF1),
    shimmerHighlight = Color(0xB3FFFFFF),
    shimmerBaseOnHero = Color(0x1AFFFFFF),
    shimmerHighlightOnHero = Color(0x24FFFFFF),
)

val DarkVelorColors = VelorColors(
    bg = Color(0xFF060B14),
    surface = Color(0xFF0D1626),
    surface2 = Color(0xFF16233A),
    ink = Color(0xFFE6ECF5),
    muted = Color(0xFF8E9BB3),
    line = Color(0xFF1C2940),
    primary = Color(0xFF9DB8FF),
    onPrimary = Color(0xFF06101F),
    hero = Color(0xFF0F2A52),
    heroMuted = Color(0xFF9FB3D9),
    onHero = Color(0xFFFFFFFF),
    heroIncome = Color(0xFF5FD6AA),
    heroExpense = Color(0xFFFF9E80),
    inverseAccent = Color(0xFF0B2545),
    accent = Color(0xFF9DB8FF),
    income = Color(0xFF5FD6AA),
    expense = Color(0xFFFF8F6B),
    shimmerBase = Color(0xFF16233A),
    shimmerHighlight = Color(0x0FFFFFFF),
    shimmerBaseOnHero = Color(0x1AFFFFFF),
    shimmerHighlightOnHero = Color(0x24FFFFFF),
)

private const val ERROR_CONTAINER_ALPHA = 0.14f

internal fun VelorColors.toColorScheme(dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = surface2,
        onPrimaryContainer = ink,
        inversePrimary = accent,
        secondary = muted,
        onSecondary = surface,
        secondaryContainer = surface2,
        onSecondaryContainer = ink,
        tertiary = accent,
        onTertiary = onPrimary,
        tertiaryContainer = surface2,
        onTertiaryContainer = ink,
        background = bg,
        onBackground = ink,
        surface = surface,
        onSurface = ink,
        surfaceVariant = surface2,
        onSurfaceVariant = muted,
        surfaceTint = primary,
        inverseSurface = ink,
        inverseOnSurface = bg,
        error = expense,
        onError = if (dark) onPrimary else surface,
        errorContainer = expense.copy(alpha = ERROR_CONTAINER_ALPHA).compositeOver(surface),
        onErrorContainer = expense,
        outline = muted,
        outlineVariant = line,
        scrim = Color.Black,
        surfaceBright = surface,
        surfaceDim = bg,
        surfaceContainerLowest = surface,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = surface2,
        surfaceContainerHighest = surface2,
    )
}
