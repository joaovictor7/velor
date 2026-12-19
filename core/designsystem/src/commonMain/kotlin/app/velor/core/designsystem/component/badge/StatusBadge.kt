package app.velor.core.designsystem.component.badge

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.badge.enums.StatusType
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.status_on_invoice
import app.velor.core.designsystem.resources.status_overdue
import app.velor.core.designsystem.resources.status_out_of_calc
import app.velor.core.designsystem.resources.status_paid
import app.velor.core.designsystem.resources.status_pending
import app.velor.core.designsystem.resources.status_receivable
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.stringResource

@Composable
fun StatusBadge(
    modifier: Modifier = Modifier,
    status: StatusType,
) {
    val colors = VelorTheme.colors
    val color = when (status) {
        StatusType.Paid, StatusType.Receivable -> colors.income
        StatusType.Pending, StatusType.Overdue -> colors.expense
        StatusType.OnInvoice -> colors.accent
        StatusType.OutOfCalc -> colors.muted
    }
    Text(
        modifier = modifier,
        text = status.label(),
        variant = TextVariant.MonoSmall,
        color = color,
        maxLines = 1,
    )
}

@Composable
internal fun StatusType.label(): String = stringResource(
    when (this) {
        StatusType.Paid -> Res.string.status_paid
        StatusType.Pending -> Res.string.status_pending
        StatusType.Receivable -> Res.string.status_receivable
        StatusType.Overdue -> Res.string.status_overdue
        StatusType.OnInvoice -> Res.string.status_on_invoice
        StatusType.OutOfCalc -> Res.string.status_out_of_calc
    }
)

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column {
            StatusType.entries.forEach { StatusBadge(status = it) }
        }
    }
}
