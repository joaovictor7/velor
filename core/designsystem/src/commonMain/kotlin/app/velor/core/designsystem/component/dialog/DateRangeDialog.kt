package app.velor.core.designsystem.component.dialog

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
import app.velor.core.designsystem.extension.dismissKeyboardOnOutsideTouch
import app.velor.core.designsystem.extension.rememberKeyboardOpen
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import org.jetbrains.compose.resources.stringResource
import app.velor.core.ui.resources.Res as UiRes
import app.velor.core.ui.resources.cancel
import app.velor.core.ui.resources.ok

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
    DatePickerDialog(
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
        DateRangePicker(state = state, modifier = Modifier.dismissKeyboardOnOutsideTouch(keyboardOpen))
    }
}
