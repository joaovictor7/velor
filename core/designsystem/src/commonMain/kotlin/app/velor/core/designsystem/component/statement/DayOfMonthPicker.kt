package app.velor.core.designsystem.component.statement

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.installment.CALENDAR_COLUMNS
import app.velor.core.designsystem.component.statement.enums.ClosingDayState
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.day_of_month_description
import app.velor.core.designsystem.resources.day_of_month_note
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.stringResource

/**
 * Content of the sheet that asks for a day of the month (1 to 31), with nothing typed; the screen puts it in an
 * `AdaptiveSheet`, whose body scrolls, and gives the title. [question] says what falls on that day.
 */
@Composable
fun DayOfMonthPicker(
    modifier: Modifier = Modifier,
    question: String,
    selectedDay: Int?,
    onSelect: (Int) -> Unit,
) {
    val muted = VelorTheme.colors.muted
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
        Text(text = question, variant = TextVariant.BodySmall, color = muted)
        DayOfMonthGrid(selectedDay = selectedDay, onSelect = onSelect)
        Text(text = stringResource(Res.string.day_of_month_note), variant = TextVariant.Caption, color = muted)
    }
}

/** The days 1 to 31 as a single choice; [tintPrevious] tints the days before [selectedDay], as `closingDayStyle`. */
@Composable
internal fun DayOfMonthGrid(
    modifier: Modifier = Modifier,
    selectedDay: Int?,
    tintPrevious: Boolean = false,
    onSelect: (Int) -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
    ) {
        (1..CLOSING_DAYS).chunked(CALENDAR_COLUMNS).forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEach { day ->
                    DayCell(
                        modifier = Modifier.weight(1f),
                        day = day,
                        style = closingDayStyle(day, selectedDay.takeIf { tintPrevious || day == it }),
                        onClick = { onSelect(day) },
                    )
                }
                repeat(CALENDAR_COLUMNS - week.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun DayCell(modifier: Modifier, day: Int, style: ClosingDayStyle, onClick: () -> Unit) {
    val colors = VelorTheme.colors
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
    val spoken = stringResource(Res.string.day_of_month_description, day)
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
        DayOfMonthPicker(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            question = "Em que dia caem esta e as próximas?",
            selectedDay = 21,
            onSelect = {},
        )
    }
}
