package app.velor.feature.transactions.presentation.ui.edit

import androidx.compose.ui.unit.Dp
import app.velor.core.designsystem.dimension.Sizing
import app.velor.core.designsystem.dimension.Spacing

internal const val STACK_FONT_SCALE = 1.3f

private const val KEYPAD_ROWS = 4
private const val KEYPAD_GAPS = 3
private const val STACKED_FIELDS = 2

/**
 * Whether the entry screen must scroll the keypad and the save button with the form: true when the height left by
 * the system bars, after the fixed header, amount, keypad and save button, cannot show the category strip and the
 * account and date fields.
 */
internal fun entryNeedsCompactLayout(windowHeight: Dp, systemBarsHeight: Dp, fontScale: Float): Boolean {
    val scale = fontScale.coerceAtLeast(1f)
    val header = Spacing.sm + Sizing.controlMd + Spacing.sm + Sizing.controlMd + Spacing.md
    val amount = Sizing.controlSm * scale + Spacing.md
    val keypad = Spacing.sm + Sizing.controlMd * KEYPAD_ROWS + Spacing.xs * KEYPAD_GAPS
    val save = Spacing.sm + Sizing.controlMd + Spacing.sm
    val category = Sizing.controlLg + Spacing.sm
    val fields = if (scale >= STACK_FONT_SCALE) {
        Sizing.controlLg * STACKED_FIELDS + Spacing.xs
    } else {
        Sizing.controlLg
    }
    val fixed = header + amount + keypad + save
    val body = category + Spacing.md + fields
    return windowHeight - systemBarsHeight - fixed < body
}
