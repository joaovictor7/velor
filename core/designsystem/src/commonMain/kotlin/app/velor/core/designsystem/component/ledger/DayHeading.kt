package app.velor.core.designsystem.component.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.day_heading_date
import app.velor.core.designsystem.resources.day_heading_month
import app.velor.core.designsystem.resources.day_heading_relative
import app.velor.core.designsystem.resources.ledger_today_balance
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.fullMonthName
import app.velor.core.designsystem.util.fullWeekdayName
import app.velor.core.designsystem.util.monthAndYearInText
import app.velor.core.designsystem.util.relativeDayName
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import androidx.compose.material3.Text as MaterialText

private val numberRadius = VelorTheme.radius.small
private val headingGap = VelorTheme.spacing.sm
private val balanceGap = VelorTheme.spacing.xs

/**
 * The day number over the icon column of the rows, and the weekday over their titles. [numberWidth] is the width of
 * that icon column. The number of [today] is filled, and the days around it are named. [showMonth] is for lists that
 * span several months.
 */
@Composable
internal fun DayHeading(
    modifier: Modifier = Modifier,
    date: LocalDate,
    today: LocalDate?,
    showMonth: Boolean,
    numberWidth: Dp,
    numberSize: TextUnit,
) {
    val colors = VelorTheme.colors
    val isToday = date == today
    val relative = relativeDayName(date = date, today = today)
    val weekday = fullWeekdayName(date.dayOfWeek)
    val dayName = if (showMonth) {
        stringResource(Res.string.day_heading_month, weekday, monthAndYearInText(date, today?.year ?: date.year))
    } else {
        weekday
    }
    val monthName = fullMonthName(date.month.ordinal + 1)
    val fullDate = stringResource(Res.string.day_heading_date, weekday, date.day, monthName.lowercase(), monthName)
    val spoken = if (relative == null) {
        fullDate
    } else {
        stringResource(Res.string.day_heading_relative, relative, fullDate)
    }
    val visible = if (relative == null) dayName else stringResource(Res.string.day_heading_relative, relative, dayName)
    val relativeLength = relative?.length ?: 0
    Row(
        modifier = modifier.clearAndSetSemantics {
            heading()
            contentDescription = spoken
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(headingGap),
    ) {
        MaterialText(
            modifier = Modifier
                .widthIn(min = numberWidth)
                .then(
                    if (isToday) {
                        Modifier.background(colors.primary, RoundedCornerShape(numberRadius))
                    } else {
                        Modifier
                    },
                ),
            text = date.day.toString(),
            style = VelorTheme.typography.amountMedium.copy(fontSize = numberSize, fontWeight = FontWeight.Bold),
            color = if (isToday) colors.onPrimary else colors.ink,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        MaterialText(
            modifier = Modifier.weight(1f, fill = false),
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = colors.ink, fontWeight = FontWeight.SemiBold)) {
                    append(visible.take(relativeLength))
                }
                append(visible.drop(relativeLength))
            },
            style = VelorTheme.typography.bodySmall,
            color = colors.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The right side of a day header: the current balance when [balanceCents] is given, or else the totals of the day. */
@Composable
internal fun DayHeaderAmount(
    balanceCents: Long?,
    totals: @Composable () -> Unit,
    currencyCode: String,
) {
    if (balanceCents == null) {
        totals()
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(balanceGap)) {
        Text(
            text = stringResource(Res.string.ledger_today_balance),
            variant = TextVariant.MonoCaption,
            color = VelorTheme.colors.muted,
        )
        MoneyText(
            cents = balanceCents,
            currencyCode = currencyCode,
            type = MoneyType.Muted,
            variant = TextVariant.MonoCaption,
        )
    }
}
