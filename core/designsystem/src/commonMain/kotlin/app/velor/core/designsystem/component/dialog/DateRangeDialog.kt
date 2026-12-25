package app.velor.core.designsystem.component.dialog

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import app.velor.core.common.extension.fromUnixToDate
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.extension.dismissKeyboardOnOutsideTouch
import app.velor.core.designsystem.extension.rememberKeyboardOpen
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.date_range
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.dayMonthYearText
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import org.jetbrains.compose.resources.stringResource
import app.velor.core.ui.resources.Res as UiRes
import app.velor.core.ui.resources.cancel
import app.velor.core.ui.resources.ok

private const val NOT_CHOSEN = "…"

/** One calendar for the two ends of a period; it only confirms with both chosen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateRangeDialog(
    start: LocalDate,
    end: LocalDate,
    maxDate: LocalDate? = null,
    minDate: LocalDate? = null,
    onConfirm: (start: LocalDate, end: LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val keyboardOpen = rememberKeyboardOpen()
    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = start.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds(),
        initialSelectedEndDateMillis = end.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds(),
        selectableDates = remember(minDate, maxDate) { Between(minDate, maxDate) },
    )
    val chosenStart = state.selectedStartDateMillis?.fromUnixToDate
    val chosenEnd = state.selectedEndDateMillis?.fromUnixToDate
    val colors = DatePickerDefaults.colors(
        containerColor = VelorTheme.colors.bg,
        dayInSelectionRangeContainerColor = VelorTheme.colors.surface2,
    )
    DatePickerDialog(
        colors = colors,
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                text = stringResource(UiRes.string.ok),
                variant = ButtonVariant.Ghost,
                enabled = chosenStart != null && chosenEnd != null,
                onClick = { if (chosenStart != null && chosenEnd != null) onConfirm(chosenStart, chosenEnd) },
            )
        },
        dismissButton = {
            Button(text = stringResource(UiRes.string.cancel), variant = ButtonVariant.Ghost, onClick = onDismiss)
        },
    ) {
        DateRangePicker(
            state = state,
            modifier = Modifier.dismissKeyboardOnOutsideTouch(keyboardOpen),
            colors = colors,
            title = null,
            headline = { ChosenPeriod(start = chosenStart, end = chosenEnd) },
        )
    }
}

@Composable
private fun ChosenPeriod(start: LocalDate?, end: LocalDate?) {
    Text(
        modifier = Modifier.padding(horizontal = VelorTheme.spacing.lg, vertical = VelorTheme.spacing.md),
        text = stringResource(
            Res.string.date_range,
            start?.let { dayMonthYearText(it, shortYear = true) } ?: NOT_CHOSEN,
            end?.let { dayMonthYearText(it, shortYear = true) } ?: NOT_CHOSEN,
        ),
        variant = TextVariant.Subtitle,
    )
}
