package app.velor.core.designsystem.component.dialog

import androidx.compose.material3.DatePicker
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import app.velor.core.common.extension.fromUnixToDate
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.extension.dismissKeyboardOnOutsideTouch
import app.velor.core.designsystem.extension.rememberKeyboardOpen
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import org.jetbrains.compose.resources.stringResource
import app.velor.core.ui.resources.Res as UiRes
import app.velor.core.ui.resources.cancel
import app.velor.core.ui.resources.ok

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateDialog(
    date: LocalDate,
    maxDate: LocalDate? = null,
    minDate: LocalDate? = null,
    onConfirm: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val keyboardOpen = rememberKeyboardOpen()
    val state = rememberDatePickerState(
        initialSelectedDateMillis = date.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds(),
        selectableDates = remember(minDate, maxDate) { Between(minDate, maxDate) },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                text = stringResource(UiRes.string.ok),
                variant = ButtonVariant.Ghost,
                onClick = { onConfirm(state.selectedDateMillis?.fromUnixToDate ?: date) },
            )
        },
        dismissButton = {
            Button(text = stringResource(UiRes.string.cancel), variant = ButtonVariant.Ghost, onClick = onDismiss)
        },
    ) {
        DatePicker(state = state, modifier = Modifier.dismissKeyboardOnOutsideTouch(keyboardOpen))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
private class Between(private val minDate: LocalDate?, private val maxDate: LocalDate?) : SelectableDates {
    private val lower = minDate?.atStartOfDayIn(TimeZone.UTC)?.toEpochMilliseconds()
    private val upper = maxDate?.atStartOfDayIn(TimeZone.UTC)?.toEpochMilliseconds()

    override fun isSelectableDate(utcTimeMillis: Long) =
        (lower == null || utcTimeMillis >= lower) && (upper == null || utcTimeMillis <= upper)

    override fun isSelectableYear(year: Int) =
        (minDate == null || year >= minDate.year) && (maxDate == null || year <= maxDate.year)
}
