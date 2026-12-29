package app.velor.feature.transactions.presentation.ui.ledger

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.header.MonthSwitcher
import app.velor.core.designsystem.component.header.ScreenHeader
import app.velor.core.designsystem.component.skeleton.SkeletonBox
import app.velor.core.designsystem.resources.ic_close
import app.velor.core.designsystem.resources.ic_search
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.fullMonthName
import app.velor.core.designsystem.util.monthYearLabel
import app.velor.core.designsystem.util.shortMonthLabel
import app.velor.core.ui.interfaces.Intent
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerIntent
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerIntentReceiver
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.ledger_month_description
import app.velor.feature.transactions.resources.ledger_search
import app.velor.feature.transactions.resources.ledger_search_close
import app.velor.feature.transactions.resources.ledger_title
import kotlinx.datetime.YearMonth
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DesignSystemRes

private val skeletonMonthWidth = 124.dp

@Composable
internal fun LedgerHeader(
    month: YearMonth,
    showsMonth: Boolean,
    loading: Boolean,
    searching: Boolean,
    compact: Boolean,
    currentYear: Int?,
    onBack: (() -> Unit)?,
    onExecuteIntent: (Intent<LedgerIntentReceiver>) -> Unit,
    onPickMonth: () -> Unit,
) {
    val searchLabel = stringResource(if (searching) Res.string.ledger_search_close else Res.string.ledger_search)
    ScreenHeader(
        title = stringResource(Res.string.ledger_title),
        onBack = onBack,
        besideTitle = if (showsMonth) {
            {
                Month(
                    month = month,
                    onExecuteIntent = onExecuteIntent,
                    onPickMonth = onPickMonth,
                    compact = compact,
                    currentYear = currentYear,
                )
            }
        } else if (loading) {
            {
                SkeletonBox(
                    width = skeletonMonthWidth,
                    height = VelorTheme.sizing.controlSm,
                    shape = RoundedCornerShape(VelorTheme.radius.medium),
                )
            }
        } else {
            null
        },
        actions = {
            IconButton(
                onClick = { onExecuteIntent(LedgerIntent.ToggleSearch) },
            ) {
                Icon(
                    modifier = Modifier.size(VelorTheme.sizing.iconMd),
                    painter = painterResource(
                        if (searching) DesignSystemRes.drawable.ic_close else DesignSystemRes.drawable.ic_search,
                    ),
                    contentDescription = searchLabel,
                )
            }
        },
    )
}

@Composable
private fun Month(
    modifier: Modifier = Modifier,
    month: YearMonth,
    onExecuteIntent: (Intent<LedgerIntentReceiver>) -> Unit,
    onPickMonth: () -> Unit,
    compact: Boolean = false,
    currentYear: Int? = null,
) {
    MonthSwitcher(
        modifier = modifier,
        compact = compact,
        label = if (compact) shortMonthLabel(month, currentYear) else monthYearLabel(month),
        onPrevious = { onExecuteIntent(LedgerIntent.PreviousMonth) },
        onNext = { onExecuteIntent(LedgerIntent.NextMonth) },
        onLabelClick = onPickMonth,
        labelDescription = stringResource(
            Res.string.ledger_month_description,
            fullMonthName(month.month.ordinal + 1),
            month.year,
        ),
    )
}
