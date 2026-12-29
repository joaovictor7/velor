package app.velor.feature.settings.presentation.ui.dataexport

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.header.ScreenHeader
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.ui.file.HandOffResult
import app.velor.core.ui.file.rememberFileExchange
import app.velor.core.ui.interfaces.Intent
import app.velor.feature.settings.presentation.component.Alert
import app.velor.feature.settings.presentation.component.CountRow
import app.velor.feature.settings.presentation.component.FileCard
import app.velor.feature.settings.presentation.component.IssueList
import app.velor.feature.settings.presentation.component.Muted
import app.velor.feature.settings.presentation.component.Section
import app.velor.feature.settings.presentation.component.Working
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
import app.velor.feature.settings.resources.exchange_warning
import app.velor.feature.settings.resources.export_delivery_failed
import app.velor.feature.settings.resources.export_delivery_incomplete
import app.velor.feature.settings.resources.export_deleted_note
import app.velor.feature.settings.resources.export_deleted
import app.velor.feature.settings.resources.export_failed_text
import app.velor.feature.settings.resources.export_failed_title
import app.velor.feature.settings.resources.export_generate
import app.velor.feature.settings.resources.export_intro
import app.velor.feature.settings.resources.export_preparing
import app.velor.feature.settings.resources.export_save
import app.velor.feature.settings.resources.export_save_web
import app.velor.feature.settings.resources.export_saved
import app.velor.feature.settings.resources.export_saved_web
import app.velor.feature.settings.resources.export_share
import app.velor.feature.settings.resources.settings_export_title
import org.jetbrains.compose.resources.stringResource
import app.velor.core.ui.resources.try_again
import app.velor.core.ui.resources.Res as UiRes

private const val ZIP_MIME = "application/zip"

@Composable
internal fun ExportScreen(
    uiState: ExportUiState,
    onExecuteIntent: (Intent<ExportIntentReceiver>) -> Unit = {},
    onBack: () -> Unit = {},
) {
    val exchange = rememberFileExchange()
    DisposableEffect(exchange) {
        exchange.clearTemporaryFiles()
        onDispose { exchange.clearTemporaryFiles() }
    }
    var shareAnchor by remember { mutableStateOf<Rect?>(null) }
    LaunchedEffect(uiState.request) {
        val request = uiState.request ?: return@LaunchedEffect
        val file = uiState.file
        val result = when {
            file == null -> HandOffResult.Failed
            request.kind == DeliveryKind.Save -> exchange.save(file.name, ZIP_MIME, file.bytes)
            else -> exchange.share(file.name, ZIP_MIME, file.bytes, shareAnchor)
        }
        onExecuteIntent(ExportIntent.Delivered(result))
    }
    AppScaffold(
        topBar = {
            ContentContainer(
                maxWidth = VelorTheme.sizing.maxWidthContent,
                header = {
                    ScreenHeader(
                        title = stringResource(Res.string.settings_export_title),
                        compact = true,
                        onBack = onBack,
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
                    when (uiState.step) {
                        ExportStep.Intro -> {
                            Muted(stringResource(Res.string.export_intro))
                            Muted(stringResource(Res.string.exchange_warning))
                        }
                        ExportStep.Preparing -> Working(stringResource(Res.string.export_preparing))
                        ExportStep.Ready -> Ready(uiState)
                        ExportStep.Failed -> {
                            Text(text = stringResource(Res.string.export_failed_title), variant = TextVariant.Subtitle)
                            Muted(stringResource(Res.string.export_failed_text))
                            IssueList(uiState.issues, uiState.issueTotal)
                        }
                        ExportStep.Unavailable -> EmptyState(
                            title = stringResource(Res.string.exchange_unavailable_title),
                            text = stringResource(Res.string.exchange_unavailable_text),
                        )
                        ExportStep.Error -> EmptyState(
                            title = stringResource(Res.string.exchange_error_title),
                            text = stringResource(Res.string.exchange_error_text),
                        )
                    }
                }
                if (uiState.step != ExportStep.Preparing) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = VelorTheme.spacing.md),
                        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
                    ) {
                        when (uiState.step) {
                            ExportStep.Intro -> Button(
                                modifier = Modifier.fillMaxWidth(),
                                text = stringResource(Res.string.export_generate),
                                onClick = { onExecuteIntent(ExportIntent.Generate) },
                            )
                            ExportStep.Ready -> {
                                val save = if (uiState.dataOnDevice) {
                                    Res.string.export_save
                                } else {
                                    Res.string.export_save_web
                                }
                                Button(
                                    modifier = Modifier.fillMaxWidth(),
                                    text = stringResource(save),
                                    enabled = !uiState.delivering,
                                    onClick = { onExecuteIntent(ExportIntent.Save) },
                                )
                                if (exchange.canShare) {
                                    Button(
                                        modifier = Modifier.fillMaxWidth()
                                            .onGloballyPositioned { shareAnchor = it.boundsInWindow() },
                                        text = stringResource(Res.string.export_share),
                                        variant = ButtonVariant.Secondary,
                                        enabled = !uiState.delivering,
                                        onClick = { onExecuteIntent(ExportIntent.Share) },
                                    )
                                }
                            }
                            else -> Retry(onExecuteIntent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Retry(onExecuteIntent: (Intent<ExportIntentReceiver>) -> Unit) {
    Button(
        modifier = Modifier.fillMaxWidth(),
        text = stringResource(UiRes.string.try_again),
        onClick = { onExecuteIntent(ExportIntent.Generate) },
    )
}

@Composable
private fun Ready(uiState: ExportUiState) {
    val file = uiState.file
    val counts = uiState.counts
    if (file != null) FileCard(file.name)
    if (counts != null) {
        Section(stringResource(Res.string.settings_export_title)) {
            CountRow(stringResource(Res.string.exchange_accounts), counts.accounts)
            CountRow(stringResource(Res.string.exchange_categories), counts.categories)
            CountRow(stringResource(Res.string.exchange_tags), counts.tags)
            CountRow(stringResource(Res.string.exchange_series), counts.series)
            CountRow(stringResource(Res.string.exchange_transactions), counts.transactions)
            if (counts.deletedOccurrences > 0) {
                CountRow(stringResource(Res.string.export_deleted), counts.deletedOccurrences)
                Muted(stringResource(Res.string.export_deleted_note))
            }
        }
    }
    Muted(stringResource(Res.string.exchange_warning))
    when (uiState.lastDelivery) {
        HandOffResult.Done -> {
            val saved = if (uiState.dataOnDevice) Res.string.export_saved else Res.string.export_saved_web
            Muted(stringResource(saved))
        }
        HandOffResult.Failed -> Alert(stringResource(Res.string.export_delivery_failed))
        HandOffResult.Incomplete -> Alert(stringResource(Res.string.export_delivery_incomplete))
        else -> Unit
    }
}
