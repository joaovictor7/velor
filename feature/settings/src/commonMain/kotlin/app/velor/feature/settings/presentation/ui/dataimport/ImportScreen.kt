package app.velor.feature.settings.presentation.ui.dataimport

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.header.ScreenHeader
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.BackInterceptor
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.exchange.FinanceExchange
import app.velor.core.domain.finance.exchange.ImportCounts
import app.velor.core.domain.finance.exchange.ImportSummary
import app.velor.core.domain.finance.sync.SyncFailure
import app.velor.core.domain.finance.sync.SyncPhase
import app.velor.core.ui.file.rememberFileExchange
import app.velor.core.ui.resources.try_again
import app.velor.core.ui.resources.Res as UiRes
import app.velor.core.ui.interfaces.Intent
import app.velor.feature.settings.presentation.component.Alert
import app.velor.feature.settings.presentation.component.CountRow
import app.velor.feature.settings.presentation.component.FileCard
import app.velor.feature.settings.presentation.component.IssueList
import app.velor.feature.settings.presentation.component.Muted
import app.velor.feature.settings.presentation.component.Section
import app.velor.feature.settings.presentation.component.Working
import app.velor.feature.settings.presentation.component.message
import app.velor.feature.settings.resources.Res
import app.velor.feature.settings.resources.exchange_accounts
import app.velor.feature.settings.resources.exchange_categories
import app.velor.feature.settings.resources.exchange_error_text
import app.velor.feature.settings.resources.exchange_error_title
import app.velor.feature.settings.resources.exchange_series
import app.velor.feature.settings.resources.exchange_tags
import app.velor.feature.settings.resources.exchange_transactions
import app.velor.feature.settings.resources.exchange_unavailable_text
import app.velor.feature.settings.resources.exchange_unavailable_title
import app.velor.feature.settings.resources.import_apply_failed
import app.velor.feature.settings.resources.import_applying
import app.velor.feature.settings.resources.import_choose
import app.velor.feature.settings.resources.import_choose_another
import app.velor.feature.settings.resources.import_confirm
import app.velor.feature.settings.resources.import_done_button
import app.velor.feature.settings.resources.import_done_changed
import app.velor.feature.settings.resources.import_done_text
import app.velor.feature.settings.resources.import_done_title
import app.velor.feature.settings.resources.import_intro
import app.velor.feature.settings.resources.import_invalid_title
import app.velor.feature.settings.resources.import_new
import app.velor.feature.settings.resources.import_note
import app.velor.feature.settings.resources.import_nothing_text
import app.velor.feature.settings.resources.import_nothing_title
import app.velor.feature.settings.resources.import_older
import app.velor.feature.settings.resources.import_problems_title
import app.velor.feature.settings.resources.import_problems_text
import app.velor.feature.settings.resources.import_confirm_note
import app.velor.feature.settings.resources.import_nothing_older_text
import app.velor.feature.settings.resources.import_warning_moved_series
import app.velor.feature.settings.resources.import_problems_total
import app.velor.feature.settings.resources.import_reading
import app.velor.feature.settings.resources.import_restored
import app.velor.feature.settings.resources.import_same
import app.velor.feature.settings.resources.import_storage_changed_text
import app.velor.feature.settings.resources.import_storage_changed_title
import app.velor.feature.settings.resources.import_too_large_text
import app.velor.feature.settings.resources.import_too_large_title
import app.velor.feature.settings.resources.import_unreadable_text
import app.velor.feature.settings.resources.import_unreadable_title
import app.velor.feature.settings.resources.import_updated
import app.velor.feature.settings.resources.import_warning_deleted
import app.velor.feature.settings.resources.import_warning_ignored_columns
import app.velor.feature.settings.resources.import_warning_ignored_entries
import app.velor.feature.settings.resources.import_warning_siglas
import app.velor.feature.settings.resources.import_warning_system_mapped
import app.velor.feature.settings.resources.import_warning_uncategorized
import app.velor.feature.settings.resources.import_warnings
import app.velor.feature.settings.resources.settings_import_title
import app.velor.feature.settings.resources.import_applying_web
import app.velor.feature.settings.resources.import_done_refused
import app.velor.feature.settings.resources.import_sending
import app.velor.feature.settings.resources.import_sending_email
import app.velor.feature.settings.resources.import_sending_failed
import app.velor.feature.settings.resources.import_sending_keep_open
import app.velor.feature.settings.resources.import_sending_offline
import app.velor.feature.settings.resources.import_sending_rate_limited
import app.velor.feature.settings.resources.import_sending_update
import app.velor.feature.settings.resources.import_storage_changed_text_web
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val archiveTypes = listOf("application/zip", "application/x-zip-compressed", "application/octet-stream")
private const val BYTES_PER_MEGABYTE = 1024 * 1024
private val retryablePhases = setOf(SyncPhase.Offline, SyncPhase.Failed, SyncPhase.Pending)

@Composable
internal fun ImportScreen(
    uiState: ImportUiState,
    onExecuteIntent: (Intent<ImportIntentReceiver>) -> Unit = {},
    onBack: () -> Unit = {},
) {
    val exchange = rememberFileExchange()
    LaunchedEffect(uiState.pickRequested) {
        if (uiState.pickRequested) {
            val result = exchange.pick(archiveTypes, FinanceExchange.MAX_ARCHIVE_BYTES)
            onExecuteIntent(ImportIntent.Picked(result))
        }
    }
    val applying = uiState.step is ImportStep.Applying
    BackInterceptor(enabled = applying, onBack = {})
    AppScaffold(
        topBar = {
            ContentContainer(
                maxWidth = VelorTheme.sizing.maxWidthContent,
                header = {
                    ScreenHeader(
                        title = stringResource(Res.string.settings_import_title),
                        compact = true,
                        onBack = if (applying) null else onBack,
                    )
                },
            )
        },
    ) {
        ContentContainer(modifier = Modifier.fillMaxSize(), maxWidth = VelorTheme.sizing.maxWidthContent) {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier.weight(1f, fill = true).verticalScroll(rememberScrollState())
                        .padding(bottom = VelorTheme.spacing.md),
                    verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
                ) {
                    StepContent(uiState.step, uiState.dataOnDevice)
                }
                if (!uiState.busy || uiState.step is ImportStep.Sending) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = VelorTheme.spacing.md),
                        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
                    ) {
                        StepActions(uiState.step, onExecuteIntent, onBack)
                    }
                }
            }
        }
    }
}

@Composable
private fun StepContent(step: ImportStep, dataOnDevice: Boolean) {
    when (step) {
        ImportStep.Choose -> {
            Muted(stringResource(Res.string.import_intro))
            Muted(stringResource(Res.string.import_note))
        }
        ImportStep.Reading -> Working(stringResource(Res.string.import_reading))
        is ImportStep.Ready -> {
            FileCard(step.fileName)
            Summary(step.preview.summary)
            Warnings(step.preview.summary, step.preview.ignoredEntries, step.preview.ignoredColumns)
            Muted(stringResource(Res.string.import_note))
            Muted(stringResource(Res.string.import_confirm_note))
            if (step.failed) Alert(stringResource(Res.string.import_apply_failed))
        }
        is ImportStep.Applying -> {
            FileCard(step.fileName)
            val applying = if (dataOnDevice) Res.string.import_applying else Res.string.import_applying_web
            Working(stringResource(applying))
        }
        is ImportStep.NothingNew -> {
            FileCard(step.fileName)
            val older = step.summary.run { accounts.olderIgnored + categories.olderIgnored + tags.olderIgnored +
                series.olderIgnored + transactions.olderIgnored }
            if (older > 0) {
                Summary(step.summary)
                EmptyState(
                    title = stringResource(Res.string.import_nothing_title),
                    text = stringResource(Res.string.import_nothing_older_text),
                )
            } else {
                EmptyState(
                    title = stringResource(Res.string.import_nothing_title),
                    text = stringResource(Res.string.import_nothing_text),
                )
            }
        }
        is ImportStep.Problems -> {
            FileCard(step.fileName)
            Text(text = stringResource(Res.string.import_problems_title), variant = TextVariant.Subtitle)
            Muted(stringResource(Res.string.import_problems_text))
            Muted(pluralStringResource(Res.plurals.import_problems_total, step.total, step.total))
            IssueList(step.issues, step.total)
        }
        is ImportStep.InvalidFile -> {
            FileCard(step.fileName)
            EmptyState(
                title = stringResource(Res.string.import_invalid_title),
                text = stringResource(step.reason.message()),
            )
        }
        ImportStep.TooLarge -> EmptyState(
            title = stringResource(Res.string.import_too_large_title),
            text = stringResource(
                Res.string.import_too_large_text, FinanceExchange.MAX_ARCHIVE_BYTES / BYTES_PER_MEGABYTE,
            ),
        )
        ImportStep.Unreadable -> EmptyState(
            title = stringResource(Res.string.import_unreadable_title),
            text = stringResource(Res.string.import_unreadable_text),
        )
        is ImportStep.Sending -> Sending(step)
        is ImportStep.Done -> {
            Text(text = stringResource(Res.string.import_done_title), variant = TextVariant.Subtitle)
            val changed = step.summary.changed
            Muted(pluralStringResource(Res.plurals.import_done_text, changed, changed))
            if (step.changedSincePreview) Muted(stringResource(Res.string.import_done_changed))
            if (step.refused > 0) {
                Alert(pluralStringResource(Res.plurals.import_done_refused, step.refused, step.refused))
            }
            Summary(step.summary)
        }
        ImportStep.StorageChanged -> EmptyState(
            title = stringResource(Res.string.import_storage_changed_title),
            text = stringResource(
                if (dataOnDevice) {
                    Res.string.import_storage_changed_text
                } else {
                    Res.string.import_storage_changed_text_web
                },
            ),
        )
        ImportStep.Unavailable -> EmptyState(
            title = stringResource(Res.string.exchange_unavailable_title),
            text = stringResource(Res.string.exchange_unavailable_text),
        )
        ImportStep.Failed -> EmptyState(
            title = stringResource(Res.string.exchange_error_title),
            text = stringResource(Res.string.exchange_error_text),
        )
    }
}

@Composable
private fun StepActions(
    step: ImportStep,
    onExecuteIntent: (Intent<ImportIntentReceiver>) -> Unit,
    onBack: () -> Unit,
) {
    val choose = { onExecuteIntent(ImportIntent.Choose) }
    when (step) {
        ImportStep.Choose -> PrimaryButton(stringResource(Res.string.import_choose), choose)
        is ImportStep.Ready -> {
            PrimaryButton(stringResource(Res.string.import_confirm)) { onExecuteIntent(ImportIntent.Confirm) }
            OtherFile(choose)
        }
        is ImportStep.NothingNew, is ImportStep.Problems, is ImportStep.InvalidFile -> OtherFile(choose)
        is ImportStep.Sending -> if (step.phase in retryablePhases) {
            PrimaryButton(stringResource(UiRes.string.try_again)) { onExecuteIntent(ImportIntent.RetrySending) }
        }
        is ImportStep.Done -> PrimaryButton(stringResource(Res.string.import_done_button), onBack)
        ImportStep.TooLarge, ImportStep.Unreadable, ImportStep.StorageChanged, ImportStep.Unavailable,
        ImportStep.Failed -> PrimaryButton(stringResource(Res.string.import_choose_another), choose)
        ImportStep.Reading, is ImportStep.Applying -> Unit
    }
}

@Composable
private fun Sending(step: ImportStep.Sending) {
    FileCard(step.fileName)
    Working(pluralStringResource(Res.plurals.import_sending, step.remaining, step.remaining))
    val problem = when (step.phase) {
        SyncPhase.Offline -> Res.string.import_sending_offline
        SyncPhase.Failed -> when (step.failure) {
            SyncFailure.RateLimited -> Res.string.import_sending_rate_limited
            SyncFailure.Network -> Res.string.import_sending_offline
            else -> Res.string.import_sending_failed
        }
        SyncPhase.EmailNotVerified -> Res.string.import_sending_email
        SyncPhase.UpdateRequired -> Res.string.import_sending_update
        SyncPhase.Synced, SyncPhase.Pending, SyncPhase.Running -> null
    }
    if (problem == null) Muted(stringResource(Res.string.import_sending_keep_open)) else Alert(stringResource(problem))
}

@Composable
private fun PrimaryButton(text: String, onClick: () -> Unit) {
    Button(modifier = Modifier.fillMaxWidth(), text = text, onClick = onClick)
}

@Composable
private fun OtherFile(onClick: () -> Unit) {
    Button(
        modifier = Modifier.fillMaxWidth(),
        text = stringResource(Res.string.import_choose_another),
        variant = ButtonVariant.Secondary,
        onClick = onClick,
    )
}

@Composable
private fun Summary(summary: ImportSummary) {
    CountsSection(stringResource(Res.string.exchange_accounts), summary.accounts)
    CountsSection(stringResource(Res.string.exchange_categories), summary.categories)
    CountsSection(stringResource(Res.string.exchange_tags), summary.tags)
    CountsSection(stringResource(Res.string.exchange_series), summary.series)
    CountsSection(stringResource(Res.string.exchange_transactions), summary.transactions)
}

@Composable
private fun CountsSection(title: String, counts: ImportCounts) {
    if (counts.total == 0) return
    Section(title) {
        if (counts.created > 0) CountRow(stringResource(Res.string.import_new), counts.created)
        if (counts.updated > 0) CountRow(stringResource(Res.string.import_updated), counts.updated)
        if (counts.restored > 0) CountRow(stringResource(Res.string.import_restored), counts.restored)
        if (counts.olderIgnored > 0) CountRow(stringResource(Res.string.import_older), counts.olderIgnored)
        if (counts.unchanged > 0) CountRow(stringResource(Res.string.import_same), counts.unchanged)
    }
}

@Composable
private fun Warnings(summary: ImportSummary, ignoredEntries: Int, ignoredColumns: Int) {
    val any = summary.repeatedSiglas + summary.uncategorizedTransactions + summary.systemCategoriesMapped +
        summary.deletedOccurrences + summary.movedSeries + ignoredEntries + ignoredColumns
    if (any == 0) return
    Section(stringResource(Res.string.import_warnings)) {
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
            if (summary.repeatedSiglas > 0) {
                val count = summary.repeatedSiglas
                Muted(pluralStringResource(Res.plurals.import_warning_siglas, count, count))
            }
            if (summary.uncategorizedTransactions > 0) {
                val count = summary.uncategorizedTransactions
                Muted(pluralStringResource(Res.plurals.import_warning_uncategorized, count, count))
            }
            if (summary.movedSeries > 0) {
                val count = summary.movedSeries
                Muted(pluralStringResource(Res.plurals.import_warning_moved_series, count, count))
            }
            if (summary.systemCategoriesMapped > 0) {
                Muted(stringResource(Res.string.import_warning_system_mapped, summary.systemCategoriesMapped))
            }
            if (summary.deletedOccurrences > 0) {
                Muted(stringResource(Res.string.import_warning_deleted, summary.deletedOccurrences))
            }
            if (ignoredEntries > 0) Muted(stringResource(Res.string.import_warning_ignored_entries, ignoredEntries))
            if (ignoredColumns > 0) Muted(stringResource(Res.string.import_warning_ignored_columns, ignoredColumns))
        }
    }
}
