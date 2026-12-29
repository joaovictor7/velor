package app.velor.feature.transactions.presentation.ui.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.field.SelectField
import app.velor.core.designsystem.component.installment.SeriesScopeOption
import app.velor.core.designsystem.component.sheet.AdaptiveSheet
import app.velor.core.designsystem.component.skeleton.SkeletonBox
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.ic_recurrence
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.rule.SeriesScopeReach
import app.velor.core.ui.interfaces.Intent
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryPicker
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.SeriesEditInfo
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntent
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntentReceiver
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditUiState
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.series_edit_all
import app.velor.feature.transactions.resources.series_edit_apply_to
import app.velor.feature.transactions.resources.series_edit_entries_count
import app.velor.feature.transactions.resources.series_edit_includes_future
import app.velor.feature.transactions.resources.series_edit_installments_count
import app.velor.feature.transactions.resources.series_edit_next_stay
import app.velor.feature.transactions.resources.series_edit_only_this
import app.velor.feature.transactions.resources.series_edit_only_this_text
import app.velor.feature.transactions.resources.series_edit_previous
import app.velor.feature.transactions.resources.series_edit_this_and_next
import app.velor.feature.transactions.resources.series_note_all_paid
import app.velor.feature.transactions.resources.series_note_all_paid_income
import app.velor.feature.transactions.resources.series_note_paid_next
import app.velor.feature.transactions.resources.series_note_paid_next_income
import app.velor.feature.transactions.resources.series_note_paid_pending
import app.velor.feature.transactions.resources.series_note_paid_pending_income
import app.velor.feature.transactions.resources.series_note_paid_stay
import app.velor.feature.transactions.resources.series_note_paid_stay_income
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DesignSystemRes

private const val RECURRING_MARKS = 12
private const val RECURRING_MARK_TARGET = 4
private const val NOTICE_LINES = 2
private val labelSkeletonWidth = 72.dp

internal enum class SeriesScopeNotice { OthersStay, AllPaid, PaidChangesNext, PaidChangesPending, PaidStay, Reach }

internal fun SeriesEditInfo.scopeNotice(): SeriesScopeNotice = when {
    thisOnly -> SeriesScopeNotice.OthersStay
    nothingPending -> SeriesScopeNotice.AllPaid
    targetPaid && scope == SeriesScope.THIS_AND_NEXT && reach.reached.size - reach.valueChangeable.size == 1 ->
        SeriesScopeNotice.PaidChangesNext
    targetPaid && scope != SeriesScope.THIS_AND_PREVIOUS -> SeriesScopeNotice.PaidChangesPending
    reach.reached.size > reach.valueChangeable.size -> SeriesScopeNotice.PaidStay
    else -> SeriesScopeNotice.Reach
}

@Composable
internal fun ScopeSection(
    uiState: TransactionEditUiState,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val info = uiState.series ?: return
    val focusManager = LocalFocusManager.current
    val label = stringResource(Res.string.series_edit_apply_to)
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        Text(
            modifier = Modifier.clearAndSetSemantics { },
            text = label,
            variant = TextVariant.Kicker,
            maxLines = 1,
            shrinkToFit = true,
        )
        SelectField(
            label = label,
            value = scopeTitle(info.scope),
            icon = DesignSystemRes.drawable.ic_recurrence,
            enabled = !uiState.saving,
            onClick = {
                focusManager.clearFocus()
                onExecuteIntent(TransactionEditIntent.SetPicker(EntryPicker.Scope))
            },
        )
        Text(
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            text = noticeText(info, income = uiState.form.type == TransactionType.INCOME),
            variant = TextVariant.Caption,
            color = VelorTheme.colors.muted,
            minLines = NOTICE_LINES,
            maxLines = NOTICE_LINES,
            shrinkToFit = true,
        )
    }
}

@Composable
internal fun ScopeSheet(
    info: SeriesEditInfo,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
    onDismiss: () -> Unit,
) {
    AdaptiveSheet(title = stringResource(Res.string.series_edit_apply_to), onDismiss = onDismiss) {
        Column(
            modifier = Modifier.selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            info.reaches.filter { it.available }.forEach { reach ->
                SeriesScopeOption(
                    title = scopeTitle(reach.scope),
                    supportingText = supportingText(info, reach),
                    highlighted = highlightedMarks(info, reach),
                    total = if (info.installment) info.count ?: 0 else RECURRING_MARKS,
                    selected = reach.scope == info.scope,
                    onClick = { onExecuteIntent(TransactionEditIntent.SelectScope(reach.scope)) },
                )
            }
        }
    }
}

@Composable
internal fun ScopeSkeleton() {
    val labelHeight = with(LocalDensity.current) { VelorTheme.typography.kicker.lineHeight.toDp() }
    val noticeLineHeight = with(LocalDensity.current) { VelorTheme.typography.caption.lineHeight.toDp() }
    val line: @Composable (Dp, Dp) -> Unit = { height, width ->
        Box(modifier = Modifier.height(height), contentAlignment = Alignment.CenterStart) {
            SkeletonBox(width = width, height = VelorTheme.spacing.sm)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        line(labelHeight, labelSkeletonWidth)
        SkeletonBox(
            modifier = Modifier.fillMaxWidth(),
            height = VelorTheme.sizing.controlMd,
            shape = RoundedCornerShape(VelorTheme.radius.large),
        )
        Column {
            line(noticeLineHeight, Dp.Unspecified)
            line(noticeLineHeight, amountSkeletonWidth)
        }
    }
}

@Composable
private fun scopeTitle(scope: SeriesScope): String = stringResource(
    when (scope) {
        SeriesScope.THIS_ONLY -> Res.string.series_edit_only_this
        SeriesScope.THIS_AND_PREVIOUS -> Res.string.series_edit_previous
        SeriesScope.THIS_AND_NEXT -> Res.string.series_edit_this_and_next
        SeriesScope.WHOLE_SERIES -> Res.string.series_edit_all
    },
)

@Composable
private fun supportingText(info: SeriesEditInfo, reach: SeriesScopeReach): String {
    val count = reach.reached.size
    return when {
        reach.scope == SeriesScope.THIS_ONLY -> stringResource(Res.string.series_edit_only_this_text)
        info.installment -> pluralStringResource(Res.plurals.series_edit_installments_count, count, count)
        reach.scope == SeriesScope.THIS_AND_PREVIOUS -> stringResource(Res.string.series_edit_next_stay)
        reach.followsFuture -> stringResource(Res.string.series_edit_includes_future)
        else -> pluralStringResource(Res.plurals.series_edit_entries_count, count, count)
    }
}

@Composable
private fun noticeText(info: SeriesEditInfo, income: Boolean): String = when (info.scopeNotice()) {
    SeriesScopeNotice.OthersStay -> stringResource(Res.string.series_edit_only_this_text)
    SeriesScopeNotice.AllPaid -> stringResource(
        if (income) Res.string.series_note_all_paid_income else Res.string.series_note_all_paid,
    )
    SeriesScopeNotice.PaidChangesNext -> stringResource(
        if (income) Res.string.series_note_paid_next_income else Res.string.series_note_paid_next,
    )
    SeriesScopeNotice.PaidChangesPending -> stringResource(
        if (income) Res.string.series_note_paid_pending_income else Res.string.series_note_paid_pending,
    )
    SeriesScopeNotice.PaidStay -> stringResource(
        if (income) Res.string.series_note_paid_stay_income else Res.string.series_note_paid_stay,
    )
    SeriesScopeNotice.Reach -> supportingText(info, info.reach)
}

private fun highlightedMarks(info: SeriesEditInfo, reach: SeriesScopeReach): Set<Int> = if (info.installment) {
    reach.reached.mapNotNull { it.installmentNumber }.toSet()
} else {
    when (reach.scope) {
        SeriesScope.THIS_ONLY -> setOf(RECURRING_MARK_TARGET)
        SeriesScope.THIS_AND_PREVIOUS -> (1..RECURRING_MARK_TARGET).toSet()
        SeriesScope.THIS_AND_NEXT -> (RECURRING_MARK_TARGET..RECURRING_MARKS).toSet()
        SeriesScope.WHOLE_SERIES -> (1..RECURRING_MARKS).toSet()
    }
}
