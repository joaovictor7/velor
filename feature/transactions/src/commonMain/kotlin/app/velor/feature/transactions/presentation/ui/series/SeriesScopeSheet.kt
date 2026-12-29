package app.velor.feature.transactions.presentation.ui.series

import androidx.compose.runtime.Composable
import app.velor.core.designsystem.component.list.ListRow
import app.velor.core.designsystem.component.sheet.AdaptiveSheet
import app.velor.core.domain.finance.rule.SeriesImpact
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.series_only_next_count
import app.velor.feature.transactions.resources.series_scope_delete_count
import app.velor.feature.transactions.resources.series_scope_only_this
import app.velor.feature.transactions.resources.series_scope_only_this_paid
import app.velor.feature.transactions.resources.series_scope_only_this_text
import app.velor.feature.transactions.resources.series_scope_paid_stay
import app.velor.feature.transactions.resources.series_scope_this_and_next
import app.velor.feature.transactions.resources.series_scope_whole
import app.velor.feature.transactions.resources.series_scope_whole_text
import app.velor.feature.transactions.resources.series_sheet_delete_title
import app.velor.feature.transactions.resources.series_sheet_stop_title
import app.velor.feature.transactions.resources.series_stop_action
import app.velor.feature.transactions.resources.series_stop_count
import app.velor.feature.transactions.resources.series_stop_none
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal enum class SeriesAction { Delete, Stop }

@Composable
internal fun SeriesScopeSheet(
    action: SeriesAction,
    impact: SeriesImpact,
    onSelect: (SeriesScope) -> Unit,
    onDismiss: () -> Unit,
) {
    val title = when (action) {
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
            if (impact.changeable > 0) {
                ListRow(
                    title = if (impact.thisOnly) {
                        stringResource(Res.string.series_scope_this_and_next)
                    } else {
                        pluralStringResource(
                            Res.plurals.series_only_next_count,
                            impact.changeable,
                            impact.changeable,
                        )
                    },
                    subtitle = thisAndNextText(impact),
                    onClick = { onSelect(SeriesScope.THIS_AND_NEXT) },
                )
            }
            ListRow(
                title = stringResource(Res.string.series_scope_whole),
                subtitle = stringResource(Res.string.series_scope_whole_text),
                onClick = { onSelect(SeriesScope.WHOLE_SERIES) },
            )
        }
    }
}

@Composable
private fun thisAndNextText(impact: SeriesImpact): String {
    val parts = mutableListOf<String>()
    parts += pluralStringResource(Res.plurals.series_scope_delete_count, impact.changeable, impact.changeable)
    if (impact.settledInRange > 0) {
        parts += pluralStringResource(Res.plurals.series_scope_paid_stay, impact.settledInRange, impact.settledInRange)
    }
    return parts.joinToString(" ")
}
