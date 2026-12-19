package app.velor.feature.transactions.presentation.ui.series

import androidx.compose.runtime.Composable
import app.velor.core.designsystem.component.list.ListRow
import app.velor.core.designsystem.component.sheet.AdaptiveSheet
import app.velor.core.domain.finance.rule.SeriesImpact
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.series_scope_delete_count
import app.velor.feature.transactions.resources.series_scope_edit_count
import app.velor.feature.transactions.resources.series_scope_only_this
import app.velor.feature.transactions.resources.series_scope_only_this_paid
import app.velor.feature.transactions.resources.series_scope_only_this_text
import app.velor.feature.transactions.resources.series_scope_paid_stay
import app.velor.feature.transactions.resources.series_scope_this_and_next
import app.velor.feature.transactions.resources.series_sheet_delete_title
import app.velor.feature.transactions.resources.series_sheet_edit_title
import app.velor.feature.transactions.resources.series_sheet_stop_title
import app.velor.feature.transactions.resources.series_stop_action
import app.velor.feature.transactions.resources.series_stop_count
import app.velor.feature.transactions.resources.series_stop_none
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal enum class SeriesAction { Edit, Delete, Stop }

@Composable
internal fun SeriesScopeSheet(
    action: SeriesAction,
    impact: SeriesImpact,
    onSelect: (SeriesScope) -> Unit,
    onDismiss: () -> Unit,
) {
    val title = when (action) {
        SeriesAction.Edit -> Res.string.series_sheet_edit_title
        SeriesAction.Delete -> Res.string.series_sheet_delete_title
        SeriesAction.Stop -> Res.string.series_sheet_stop_title
    }
    AdaptiveSheet(title = stringResource(title), onDismiss = onDismiss) {
        if (action == SeriesAction.Stop) {
            ListRow(
                title = stringResource(Res.string.series_stop_action),
                subtitle = if (impact.nextPending > 0) {
                    pluralStringResource(Res.plurals.series_stop_count, impact.nextPending, impact.nextPending)
                } else {
                    stringResource(Res.string.series_stop_none)
                },
                onClick = { onSelect(SeriesScope.THIS_AND_NEXT) },
            )
        } else {
            ListRow(
                title = stringResource(Res.string.series_scope_only_this),
                subtitle = stringResource(
                    if (impact.thisOnly) {
                        Res.string.series_scope_only_this_text
                    } else {
                        Res.string.series_scope_only_this_paid
                    },
                ),
                onClick = { onSelect(SeriesScope.THIS_ONLY) },
                enabled = impact.thisOnly,
            )
            val count = if (action == SeriesAction.Edit) {
                Res.plurals.series_scope_edit_count
            } else {
                Res.plurals.series_scope_delete_count
            }
            val changed = pluralStringResource(count, impact.changeable, impact.changeable)
            val kept = if (impact.settledKept > 0) {
                " " + pluralStringResource(Res.plurals.series_scope_paid_stay, impact.settledKept, impact.settledKept)
            } else {
                ""
            }
            ListRow(
                title = stringResource(Res.string.series_scope_this_and_next),
                subtitle = changed + kept,
                onClick = { onSelect(SeriesScope.THIS_AND_NEXT) },
            )
        }
    }
}
