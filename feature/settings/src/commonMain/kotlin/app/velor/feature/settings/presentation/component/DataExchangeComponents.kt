package app.velor.feature.settings.presentation.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.list.ListRow
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.exchange.ExchangeFile
import app.velor.core.domain.finance.exchange.ImportIssue
import app.velor.core.domain.finance.exchange.ImportIssueReason
import app.velor.feature.settings.resources.Res
import app.velor.feature.settings.resources.exchange_accounts
import app.velor.feature.settings.resources.exchange_categories
import app.velor.feature.settings.resources.exchange_series
import app.velor.feature.settings.resources.exchange_transactions
import app.velor.feature.settings.resources.import_problems_shown
import app.velor.feature.settings.resources.issue_broken_rule
import app.velor.feature.settings.resources.issue_closing_day
import app.velor.feature.settings.resources.issue_columns
import app.velor.feature.settings.resources.issue_conflict
import app.velor.feature.settings.resources.issue_currency_locked
import app.velor.feature.settings.resources.issue_currency_mismatch
import app.velor.feature.settings.resources.issue_damaged
import app.velor.feature.settings.resources.issue_duplicate_file
import app.velor.feature.settings.resources.issue_duplicate_slot
import app.velor.feature.settings.resources.issue_file
import app.velor.feature.settings.resources.issue_flow
import app.velor.feature.settings.resources.issue_flow_in_use
import app.velor.feature.settings.resources.issue_format
import app.velor.feature.settings.resources.issue_invalid_choice
import app.velor.feature.settings.resources.issue_invalid_counter_amount
import app.velor.feature.settings.resources.issue_invalid_date
import app.velor.feature.settings.resources.issue_invalid_id
import app.velor.feature.settings.resources.issue_invalid_number
import app.velor.feature.settings.resources.issue_invalid_text
import app.velor.feature.settings.resources.issue_invalid_time
import app.velor.feature.settings.resources.issue_location
import app.velor.feature.settings.resources.issue_malformed
import app.velor.feature.settings.resources.issue_missing_counter_amount
import app.velor.feature.settings.resources.issue_missing_file
import app.velor.feature.settings.resources.issue_missing_value
import app.velor.feature.settings.resources.issue_newer_version
import app.velor.feature.settings.resources.issue_not_a_zip
import app.velor.feature.settings.resources.issue_not_read_back
import app.velor.feature.settings.resources.issue_not_utf8
import app.velor.feature.settings.resources.issue_out_of_range
import app.velor.feature.settings.resources.issue_series_link
import app.velor.feature.settings.resources.issue_settlement
import app.velor.feature.settings.resources.issue_storage_changed
import app.velor.feature.settings.resources.issue_subject
import app.velor.feature.settings.resources.issue_system_category
import app.velor.feature.settings.resources.issue_too_large
import app.velor.feature.settings.resources.issue_unexpected_counter_amount
import app.velor.feature.settings.resources.issue_unexpected_next_statement
import app.velor.feature.settings.resources.issue_unknown_reference
import app.velor.feature.settings.resources.issue_unsupported_currency
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun FileCard(name: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(VelorTheme.colors.surface2, RoundedCornerShape(VelorTheme.radius.large))
            .padding(VelorTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = name, variant = TextVariant.MonoCaption, maxLines = 2)
    }
}

@Composable
internal fun CountRow(label: String, value: Int) {
    ListRow(
        title = label,
        trailing = { Text(text = value.toString(), variant = TextVariant.MonoCaption) },
    )
}

@Composable
internal fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        Text(text = title, variant = TextVariant.Kicker, color = VelorTheme.colors.muted)
        Divider()
        content()
    }
}

@Composable
internal fun Muted(text: String) {
    Text(text = text, variant = TextVariant.BodySmall, color = VelorTheme.colors.muted)
}

@Composable
internal fun Alert(text: String) {
    Text(
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
        text = text,
        variant = TextVariant.BodySmall,
        color = VelorTheme.colors.expense,
    )
}

@Composable
internal fun Working(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(VelorTheme.sizing.iconMd),
            strokeWidth = VelorTheme.stroke.regular,
            color = VelorTheme.colors.primary,
        )
        Text(text = text, variant = TextVariant.BodySmall, color = VelorTheme.colors.muted)
    }
}

@Composable
internal fun IssueList(issues: List<ImportIssue>, total: Int) {
    Column {
        issues.forEach { issue ->
            val where = issue.file?.let { stringResource(it.label()) } ?: stringResource(Res.string.issue_file)
            val subject = issue.subject
            val row = issue.row
            val location = when {
                subject != null -> stringResource(Res.string.issue_subject, where, subject)
                row != null -> stringResource(Res.string.issue_location, where, row)
                else -> where
            }
            Divider()
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = VelorTheme.spacing.sm),
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
            ) {
                Text(text = location, variant = TextVariant.BodySmall, color = VelorTheme.colors.muted)
                Text(text = stringResource(issue.reason.message()), variant = TextVariant.BodyMedium)
            }
        }
        Divider()
        if (total > issues.size) {
            Muted(stringResource(Res.string.import_problems_shown, issues.size, total))
        }
    }
}

internal fun ExchangeFile.label(): StringResource = when (this) {
    ExchangeFile.ACCOUNTS -> Res.string.exchange_accounts
    ExchangeFile.CATEGORIES -> Res.string.exchange_categories
    ExchangeFile.TRANSACTIONS -> Res.string.exchange_transactions
    ExchangeFile.SERIES -> Res.string.exchange_series
}

internal fun ImportIssueReason.message(): StringResource = when (this) {
    ImportIssueReason.NotAZip -> Res.string.issue_not_a_zip
    ImportIssueReason.ZipEncrypted, ImportIssueReason.ZipUnsupported, ImportIssueReason.ZipCorrupt ->
        Res.string.issue_damaged
    ImportIssueReason.ArchiveTooLarge, ImportIssueReason.ContentTooLarge, ImportIssueReason.TooManyEntries,
    ImportIssueReason.TooManyRows -> Res.string.issue_too_large
    ImportIssueReason.MissingFile -> Res.string.issue_missing_file
    ImportIssueReason.DuplicateFile -> Res.string.issue_duplicate_file
    ImportIssueReason.NotUtf8 -> Res.string.issue_not_utf8
    ImportIssueReason.MalformedCsv, ImportIssueReason.EmptyFile, ImportIssueReason.DelimiterAmbiguous,
    ImportIssueReason.WrongCellCount -> Res.string.issue_malformed
    ImportIssueReason.MissingColumn, ImportIssueReason.DuplicateColumn -> Res.string.issue_columns
    ImportIssueReason.MissingFormat, ImportIssueReason.InvalidFormat -> Res.string.issue_format
    ImportIssueReason.UnsupportedFormatVersion -> Res.string.issue_newer_version
    ImportIssueReason.MissingValue -> Res.string.issue_missing_value
    ImportIssueReason.InvalidId, ImportIssueReason.DuplicateId -> Res.string.issue_invalid_id
    ImportIssueReason.InvalidNumber -> Res.string.issue_invalid_number
    ImportIssueReason.InvalidDate -> Res.string.issue_invalid_date
    ImportIssueReason.InvalidTimestamp -> Res.string.issue_invalid_time
    ImportIssueReason.InvalidBoolean, ImportIssueReason.InvalidChoice -> Res.string.issue_invalid_choice
    ImportIssueReason.InvalidText -> Res.string.issue_invalid_text
    ImportIssueReason.AmountOutOfRange, ImportIssueReason.DateOutOfRange -> Res.string.issue_out_of_range
    ImportIssueReason.BrokenRule -> Res.string.issue_broken_rule
    ImportIssueReason.UnknownAccount, ImportIssueReason.UnknownCategory, ImportIssueReason.UnknownSeries ->
        Res.string.issue_unknown_reference
    ImportIssueReason.CategoryFlowMismatch -> Res.string.issue_flow
    ImportIssueReason.CategoryFlowInUse -> Res.string.issue_flow_in_use
    ImportIssueReason.DuplicateSystemKey, ImportIssueReason.InvalidSystemKey -> Res.string.issue_system_category
    ImportIssueReason.SeriesLinkMismatch -> Res.string.issue_series_link
    ImportIssueReason.DuplicateInstallment, ImportIssueReason.DuplicateOccurrenceMonth ->
        Res.string.issue_duplicate_slot
    ImportIssueReason.SameTimestampDifferentContent -> Res.string.issue_conflict
    ImportIssueReason.SettlementNotAllowed -> Res.string.issue_settlement
    ImportIssueReason.InvalidClosingDay -> Res.string.issue_closing_day
    ImportIssueReason.UnsupportedCurrency -> Res.string.issue_unsupported_currency
    ImportIssueReason.CurrencyLocked -> Res.string.issue_currency_locked
    ImportIssueReason.CurrencyMismatch -> Res.string.issue_currency_mismatch
    ImportIssueReason.MissingCounterAmount -> Res.string.issue_missing_counter_amount
    ImportIssueReason.InvalidCounterAmount -> Res.string.issue_invalid_counter_amount
    ImportIssueReason.UnexpectedCounterAmount -> Res.string.issue_unexpected_counter_amount
    ImportIssueReason.UnexpectedNextStatement -> Res.string.issue_unexpected_next_statement
    ImportIssueReason.StorageChanged -> Res.string.issue_storage_changed
    ImportIssueReason.NotReadBack -> Res.string.issue_not_read_back
}
