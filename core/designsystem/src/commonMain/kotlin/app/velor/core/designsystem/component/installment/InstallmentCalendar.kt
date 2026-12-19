package app.velor.core.designsystem.component.installment

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.choice.ChoiceCard
import app.velor.core.designsystem.component.installment.enums.CalendarMark
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_check
import app.velor.core.designsystem.resources.ic_clock
import app.velor.core.designsystem.resources.ic_invoice
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private val cellHeight = VelorTheme.sizing.iconLg + VelorTheme.spacing.xxs

class InstallmentCalendarDay(val day: Int, val mark: CalendarMark)

/**
 * Three-week miniature that shows where the installments fall. Days 1 and up start after [leadingBlanks] empty
 * cells (the weekday offset); [marks] gives the marked days, drawn as an icon in place of the number. The
 * whole thing reads as one image with [description], since the colours carry the meaning.
 */
@Composable
fun InstallmentCalendar(
    modifier: Modifier = Modifier,
    marks: List<InstallmentCalendarDay>,
    description: String,
    leadingBlanks: Int = 0,
) {
    val byDay = marks.associateBy { it.day }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Image
            },
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
    ) {
        calendarCells(leadingBlanks).chunked(CALENDAR_COLUMNS).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs)) {
                week.forEach { day ->
                    Cell(modifier = Modifier.weight(1f), day = day, mark = day?.let { byDay[it]?.mark })
                }
            }
        }
    }
}

@Composable
private fun Cell(modifier: Modifier, day: Int?, mark: CalendarMark?) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.small)
    val background: Color
    val tint: Color
    val icon: DrawableResource?
    when (mark) {
        CalendarMark.Invoice -> {
            background = colors.primary
            tint = colors.onPrimary
            icon = Res.drawable.ic_invoice
        }
        CalendarMark.Paid -> {
            background = colors.successSoft
            tint = colors.flowIncome
            icon = Res.drawable.ic_check
        }
        CalendarMark.Pending -> {
            background = colors.warningSoft
            tint = colors.warning
            icon = Res.drawable.ic_clock
        }
        null -> {
            background = Color.Transparent
            tint = colors.muted
            icon = null
        }
    }
    Box(
        modifier = modifier.heightIn(min = cellHeight).background(background, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Icon(
                modifier = Modifier.size(VelorTheme.sizing.iconSm),
                painter = painterResource(icon),
                contentDescription = null,
                tint = tint,
            )
        } else if (day != null) {
            Text(
                text = day.toString(),
                variant = TextVariant.MonoCaption,
                color = tint,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.md).selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            ChoiceCard(title = "Tudo no dia 1", text = "Já contam como pagas.", selected = true, onClick = {}) {
                InstallmentCalendar(
                    marks = listOf(
                        InstallmentCalendarDay(1, CalendarMark.Invoice),
                        InstallmentCalendarDay(5, CalendarMark.Paid),
                        InstallmentCalendarDay(12, CalendarMark.Paid),
                        InstallmentCalendarDay(19, CalendarMark.Paid),
                    ),
                    description = "Parcelas em 1, 5, 12 e 19",
                    leadingBlanks = 2,
                )
            }
            ChoiceCard(title = "Uma a uma, no dia", text = "Você marca cada uma.", selected = false, onClick = {}) {
                InstallmentCalendar(
                    marks = listOf(
                        InstallmentCalendarDay(5, CalendarMark.Pending),
                        InstallmentCalendarDay(12, CalendarMark.Pending),
                        InstallmentCalendarDay(19, CalendarMark.Pending),
                    ),
                    description = "Parcelas em 5, 12 e 19",
                    leadingBlanks = 2,
                )
            }
        }
    }
}
