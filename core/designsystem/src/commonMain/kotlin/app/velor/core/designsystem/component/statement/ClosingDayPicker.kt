package app.velor.core.designsystem.component.statement

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Density
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.installment.CALENDAR_COLUMNS
import app.velor.core.designsystem.component.statement.enums.ClosingDayState
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.statement_closing_clear
import app.velor.core.designsystem.resources.statement_closing_day_description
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
@OptIn(ExperimentalLayoutApi::class)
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
        Column(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
        ) {
            (1..CLOSING_DAYS).chunked(CALENDAR_COLUMNS).forEach { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    week.forEach { day ->
                        DayCell(
                            modifier = Modifier.weight(1f),
                            day = day,
                            selectedDay = selectedDay,
                            onClick = { onSelect(day) },
                        )
                    }
                    repeat(CALENDAR_COLUMNS - week.size) { Spacer(modifier = Modifier.weight(1f)) }
                }
            }
        }
        if (selectedDay != null) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
            ) {
                LegendItem(
                    text = stringResource(Res.string.statement_closing_this_statement),
                    swatch = Modifier.background(colors.surface2, RoundedCornerShape(VelorTheme.radius.tiny)),
                )
                LegendItem(
                    text = stringResource(Res.string.statement_closing_next_statement),
                    swatch = Modifier.border(
                        VelorTheme.stroke.hairline,
                        colors.line,
                        RoundedCornerShape(VelorTheme.radius.tiny),
                    ),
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
private fun LegendItem(text: String, swatch: Modifier) {
    Row(
        modifier = Modifier.clearAndSetSemantics { },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        Box(modifier = Modifier.size(VelorTheme.sizing.iconSm).then(swatch))
        Text(text = text, variant = TextVariant.Caption, color = VelorTheme.colors.muted)
    }
}

@Composable
private fun DayCell(modifier: Modifier, day: Int, selectedDay: Int?, onClick: () -> Unit) {
    val colors = VelorTheme.colors
    val style = closingDayStyle(day, selectedDay)
    val round = CornerSize(VelorTheme.radius.medium)
    val shape = RoundedCornerShape(
        topStart = if (style.roundStart) round else ZeroCornerSize,
        topEnd = if (style.roundEnd) round else ZeroCornerSize,
        bottomEnd = if (style.roundEnd) round else ZeroCornerSize,
        bottomStart = if (style.roundStart) round else ZeroCornerSize,
    )
    val selected = style.state == ClosingDayState.Selected
    val background = when (style.state) {
        ClosingDayState.Selected -> colors.primary
        ClosingDayState.InStatement -> colors.surface2
        ClosingDayState.Other -> Color.Transparent
    }
    val spoken = stringResource(Res.string.statement_closing_day_description, day)
    Box(
        modifier = modifier
            .heightIn(min = VelorTheme.sizing.controlMd)
            .clip(shape)
            .background(background, shape)
            .pointerInteraction(shape = shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .clearAndSetSemantics { contentDescription = spoken },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = day.toString(),
            variant = TextVariant.AmountSmall,
            color = if (selected) colors.onPrimary else colors.ink,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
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
