package app.velor.core.designsystem.component.header

import androidx.compose.runtime.Composable
import app.velor.core.designsystem.component.sheet.AdaptiveSheet
import kotlinx.datetime.YearMonth

@Composable
fun MonthPickerSheet(
    title: String,
    selected: YearMonth,
    current: YearMonth,
    lastMonth: YearMonth? = null,
    onSelect: (YearMonth) -> Unit,
    onDismiss: () -> Unit,
) {
    AdaptiveSheet(title = title, onDismiss = onDismiss) {
        MonthPicker(
            selected = selected,
            current = current,
            lastMonth = lastMonth,
            onSelect = {
                onDismiss()
                onSelect(it)
            },
        )
    }
}
