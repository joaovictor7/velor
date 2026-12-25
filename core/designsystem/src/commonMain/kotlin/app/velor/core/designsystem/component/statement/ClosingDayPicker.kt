package app.velor.core.designsystem.component.statement

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Density
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.statement_closing_clear
import app.velor.core.designsystem.resources.statement_closing_next_statement
import app.velor.core.designsystem.resources.statement_closing_note
import app.velor.core.designsystem.resources.statement_closing_question
import app.velor.core.designsystem.resources.statement_closing_this_statement
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.stringResource

/**
 * Content of the sheet that asks on which day of the month the card statement closes (1 to 31); the screen puts it in
 * an `AdaptiveSheet`, whose body scrolls, and gives the title. The days before [selectedDay] are tinted as "this
 * invoice" (nothing is tinted with day 1 or null); the legend shows only with a day chosen. The "no invoice" button
 * shows only when [onClear] is given.
 */
@Composable
fun ClosingDayPicker(
    modifier: Modifier = Modifier,
    selectedDay: Int?,
    onSelect: (Int) -> Unit,
    onClear: (() -> Unit)? = null,
) {
    val colors = VelorTheme.colors
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
        Text(
            text = stringResource(Res.string.statement_closing_question),
            variant = TextVariant.BodySmall,
            color = colors.muted,
        )
        DayOfMonthGrid(selectedDay = selectedDay, tintPrevious = true, onSelect = onSelect)
        if (selectedDay != null) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
            ) {
                LegendItem(
                    text = stringResource(Res.string.statement_closing_this_statement),
                    fill = colors.surface2,
                )
                LegendItem(
                    text = stringResource(Res.string.statement_closing_next_statement),
                    outline = colors.line,
                )
            }
        }
        Text(
            text = stringResource(Res.string.statement_closing_note),
            variant = TextVariant.Caption,
            color = colors.muted,
        )
        if (onClear != null) {
            Button(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(Res.string.statement_closing_clear),
                variant = ButtonVariant.Secondary,
                onClick = onClear,
            )
        }
    }
}

@Composable
private fun LegendItem(text: String, fill: Color = Color.Transparent, outline: Color = Color.Transparent) {
    val shape = RoundedCornerShape(VelorTheme.radius.tiny)
    Row(
        modifier = Modifier.clearAndSetSemantics { },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        Box(
            modifier = Modifier
                .size(VelorTheme.sizing.iconSm)
                .background(fill, shape)
                .border(VelorTheme.stroke.hairline, outline, shape),
        )
        Text(text = text, variant = TextVariant.Caption, color = VelorTheme.colors.muted)
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.lg),
        ) {
            ClosingDayPicker(selectedDay = 25, onSelect = {}, onClear = {})
            ClosingDayPicker(selectedDay = 1, onSelect = {})
            ClosingDayPicker(selectedDay = null, onSelect = {})
        }
    }
}

@Composable
@Preview(name = "320dp 1.3x", widthDp = 320)
private fun NarrowLargeFontPreview() {
    VelorTheme {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.3f)) {
            ClosingDayPicker(
                modifier = Modifier.padding(VelorTheme.spacing.md),
                selectedDay = 31,
                onSelect = {},
                onClear = {},
            )
        }
    }
}
