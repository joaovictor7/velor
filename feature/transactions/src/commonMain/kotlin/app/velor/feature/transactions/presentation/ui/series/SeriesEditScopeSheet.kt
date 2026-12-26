package app.velor.feature.transactions.presentation.ui.series

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import app.velor.core.designsystem.component.installment.SeriesScopeOption
import app.velor.core.designsystem.component.sheet.AdaptiveSheet
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.series_edit_next_count
import app.velor.feature.transactions.resources.series_edit_next_monthly_text
import app.velor.feature.transactions.resources.series_edit_only_this
import app.velor.feature.transactions.resources.series_edit_only_this_text
import app.velor.feature.transactions.resources.series_edit_sheet_title
import app.velor.feature.transactions.resources.series_edit_this_and_next
import app.velor.feature.transactions.resources.series_only_next
import app.velor.feature.transactions.resources.series_only_next_count
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal data class EditScopes(
    val monthly: Boolean,
    val total: Int,
    val onlyThis: Set<Int>,
    val nextOnes: Set<Int>,
    val nextAvailable: Boolean,
    val keepsTarget: Boolean = false,
    val nextCount: Int = 0,
)

private const val MONTHLY_MARKS = 12
private const val MONTHLY_MARK_FROM = 4

@Composable
internal fun SeriesEditScopeSheet(scopes: EditScopes, onSelect: (SeriesScope) -> Unit, onDismiss: () -> Unit) {
    val total = if (scopes.monthly) MONTHLY_MARKS else scopes.total
    val onlyThis = if (scopes.monthly) setOf(MONTHLY_MARK_FROM) else scopes.onlyThis
    val monthlyFrom = if (scopes.keepsTarget) MONTHLY_MARK_FROM + 1 else MONTHLY_MARK_FROM
    val nextOnes = if (scopes.monthly) (monthlyFrom..MONTHLY_MARKS).toSet() else scopes.nextOnes
    AdaptiveSheet(title = stringResource(Res.string.series_edit_sheet_title), onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm)) {
            SeriesScopeOption(
                title = stringResource(Res.string.series_edit_only_this),
                supportingText = stringResource(Res.string.series_edit_only_this_text),
                highlighted = onlyThis,
                total = total,
                onClick = { onSelect(SeriesScope.THIS_ONLY) },
            )
            SeriesScopeOption(
                title = if (scopes.keepsTarget) {
                    onlyNextTitle(scopes.nextCount)
                } else {
                    stringResource(Res.string.series_edit_this_and_next)
                },
                supportingText = if (scopes.monthly) {
                    stringResource(Res.string.series_edit_next_monthly_text)
                } else {
                    pluralStringResource(Res.plurals.series_edit_next_count, nextOnes.size, nextOnes.size)
                },
                highlighted = nextOnes,
                total = total,
                onClick = { onSelect(SeriesScope.THIS_AND_NEXT) },
            )
        }
    }
}

@Composable
internal fun onlyNextTitle(count: Int): String = if (count > 0) {
    pluralStringResource(Res.plurals.series_only_next_count, count, count)
} else {
    stringResource(Res.string.series_only_next)
}
