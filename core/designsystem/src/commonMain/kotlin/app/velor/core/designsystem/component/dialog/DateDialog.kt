package app.velor.core.designsystem.component.dialog

import androidx.compose.material3.DatePicker
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.velor.core.common.extension.fromUnixToDate
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonVariant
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
    onConfirm: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = date.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds(),
        selectableDates = remember(maxDate) { UpTo(maxDate) },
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
        DatePicker(state = state)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
private class UpTo(private val maxDate: LocalDate?) : SelectableDates {
    private val limit = maxDate?.atStartOfDayIn(TimeZone.UTC)?.toEpochMilliseconds()

    override fun isSelectableDate(utcTimeMillis: Long) = limit == null || utcTimeMillis <= limit

    override fun isSelectableYear(year: Int) = maxDate == null || year <= maxDate.year
}
