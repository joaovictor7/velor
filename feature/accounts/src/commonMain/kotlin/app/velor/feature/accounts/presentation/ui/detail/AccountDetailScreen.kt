package app.velor.feature.accounts.presentation.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.common.extension.fromDateToString
import app.velor.core.designsystem.component.account.BalanceAdjustCard
import app.velor.core.designsystem.component.amount.AmountDisplay
import app.velor.core.designsystem.component.delta.DeltaLabel
import app.velor.core.designsystem.component.keypad.Keypad
import app.velor.core.domain.finance.model.AmountKey
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.card.AmountPair
import app.velor.core.designsystem.component.ledger.DayHeader
import app.velor.core.designsystem.component.ledger.LedgerEntryRow
import app.velor.core.designsystem.util.monthYearLabel
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.dialog.ConfirmDialog
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.header.ScreenHeader
import app.velor.core.designsystem.composition.BackInterceptor
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.sheet.AdaptiveSheet
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.component.skeleton.LedgerRowSkeleton
import app.velor.core.designsystem.component.skeleton.Skeleton
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.ic_edit
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.router.model.NavigationModel
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.accounts.presentation.mapper.AccountItem
import app.velor.feature.accounts.presentation.ui.component.label
import app.velor.feature.accounts.presentation.ui.component.trendOf
import app.velor.feature.accounts.presentation.ui.detail.viewmodel.AccountDetailIntent
import app.velor.feature.accounts.presentation.ui.detail.viewmodel.AccountDetailIntentReceiver
import app.velor.feature.accounts.presentation.ui.detail.viewmodel.AccountDetailUiEvent
import app.velor.feature.accounts.presentation.ui.detail.viewmodel.AccountDetailUiState
import app.velor.feature.accounts.presentation.ui.detail.viewmodel.AdjustState
import app.velor.feature.accounts.presentation.ui.detail.viewmodel.DetailStatus
import app.velor.feature.accounts.resources.Res
import app.velor.feature.accounts.resources.account_adjust
import app.velor.feature.accounts.resources.account_adjust_confirm
import app.velor.feature.accounts.resources.account_archive
import app.velor.feature.accounts.resources.account_archived_badge
import app.velor.feature.accounts.resources.account_balance_today
import app.velor.feature.accounts.resources.account_delete
import app.velor.feature.accounts.resources.account_delete_confirm
import app.velor.feature.accounts.resources.account_delete_text
import app.velor.feature.accounts.resources.account_delete_title
import app.velor.feature.accounts.resources.account_detail_title
import app.velor.feature.accounts.resources.account_edit
import app.velor.feature.accounts.resources.account_forecast
import app.velor.feature.accounts.resources.account_group_title
import app.velor.feature.accounts.resources.account_has_transactions_hint
import app.velor.feature.accounts.resources.account_invoice_months
import app.velor.feature.accounts.resources.account_launch
import app.velor.feature.accounts.resources.account_month_empty
import app.velor.feature.accounts.resources.account_month_entries
import app.velor.feature.accounts.resources.account_month_result
import app.velor.feature.accounts.resources.account_transfer
import app.velor.feature.accounts.resources.account_closing_day
import app.velor.feature.accounts.resources.account_installments_day1
import app.velor.feature.accounts.resources.account_not_found
import app.velor.feature.accounts.resources.account_outside_total
import app.velor.feature.accounts.resources.account_unarchive
import app.velor.feature.accounts.resources.accounts_error_text
import app.velor.feature.accounts.resources.accounts_error_title
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.designsystem.resources.amount_entry_sign
import app.velor.core.ui.resources.Res as UiRes
import app.velor.core.ui.resources.cancel
import app.velor.core.ui.resources.try_again

private val contentMaxWidth = VelorTheme.sizing.maxWidthContent

@Composable
internal fun AccountDetailScreen(
    uiState: AccountDetailUiState,
    uiEvent: Flow<AccountDetailUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<AccountDetailIntentReceiver>) -> Unit = {},
    onNavigate: (NavigationModel) -> Unit = {},
    onBack: () -> Unit = {},
) {
    UiEventsObserver(uiEvent) { event ->
        when (event) {
            is AccountDetailUiEvent.NavigateTo -> onNavigate(event.navigationModel)
        }
    }
    LaunchedEffect(uiState.closed) { if (uiState.closed) onBack() }
    BackInterceptor(enabled = uiState.busy, onBack = {})
    val editLabel = stringResource(Res.string.account_edit)
    AppScaffold(
        topBar = {
            ContentContainer(
                maxWidth = contentMaxWidth,
                header = {
                    ScreenHeader(
                        title = stringResource(Res.string.account_detail_title),
                        compact = true,
                        onBack = { if (!uiState.busy) onBack() },
                        actions = if (uiState.account != null) {
                            {
                                IconButton(onClick = { onExecuteIntent(AccountDetailIntent.Edit) }) {
                                    Icon(
                                        modifier = Modifier.size(VelorTheme.sizing.iconMd),
                                        painter = painterResource(DesignSystemRes.drawable.ic_edit),
                                        contentDescription = editLabel,
                                    )
                                }
                            }
                        } else {
                            null
                        },
                    )
                },
            )
        },
    ) {
        ContentContainer(
            modifier = if (uiState.status == DetailStatus.Ready) {
                Modifier.fillMaxSize()
            } else {
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            },
            maxWidth = contentMaxWidth,
        ) {
            when (uiState.status) {
                DetailStatus.Loading -> Skeleton(
                    loading = true,
                    placeholder = { Column { repeat(2) { LedgerRowSkeleton(index = it) } } },
                    content = {},
                )
                DetailStatus.NotFound -> EmptyState(title = stringResource(Res.string.account_not_found))
                DetailStatus.Error -> EmptyState(
                    title = stringResource(Res.string.accounts_error_title),
                    text = stringResource(Res.string.accounts_error_text),
                    action = {
                        Button(
                            text = stringResource(UiRes.string.try_again),
                            onClick = { onExecuteIntent(AccountDetailIntent.Retry) },
                        )
                    },
                )
                DetailStatus.Ready -> uiState.account?.let { account ->
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        item(key = "detail") {
                            DetailContent(
                                account = account,
                                forecastDate = uiState.forecastDate,
                                monthResultCents = uiState.monthResultCents,
                                hasTransactions = uiState.hasTransactions,
                                canTransfer = uiState.canTransfer,
                                busy = uiState.busy,
                                onExecuteIntent = onExecuteIntent,
                            )
                        }
                        monthEntries(uiState = uiState, onExecuteIntent = onExecuteIntent)
                    }
                }
            }
        }
    }
    uiState.adjust?.let { adjust ->
        AdjustSheet(account = uiState.account, adjust = adjust, onExecuteIntent = onExecuteIntent)
    }
    if (uiState.deleteConfirmVisible) {
        ConfirmDialog(
            title = stringResource(Res.string.account_delete_title),
            text = stringResource(Res.string.account_delete_text),
            confirmLabel = stringResource(Res.string.account_delete_confirm),
            dismissLabel = stringResource(UiRes.string.cancel),
            destructive = true,
            onConfirm = { onExecuteIntent(AccountDetailIntent.ConfirmDelete) },
            onDismiss = { onExecuteIntent(AccountDetailIntent.DismissDelete) },
        )
    }
}

@Composable
private fun DetailContent(
    account: AccountItem,
    forecastDate: LocalDate?,
    monthResultCents: Long,
    hasTransactions: Boolean,
    canTransfer: Boolean,
    busy: Boolean,
    onExecuteIntent: (Intent<AccountDetailIntentReceiver>) -> Unit,
) {
    val colors = VelorTheme.colors
    val trend = account.forecastChangeCents?.let { trendOf(it, forecastDate, account.currency) }
    Column(
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.lg),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
        ) {
            Sigla(text = account.sigla, size = SiglaSize.Large, imageUrl = account.logoUrl)
            Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs)) {
                Text(text = account.name, variant = TextVariant.Title)
                Text(
                    text = listOfNotNull(stringResource(account.kind.label), account.institutionName)
                        .joinToString(" · "),
                    variant = TextVariant.BodySmall,
                    color = colors.muted,
                )
                if (account.settlesInstallments) {
                    Text(
                        text = account.statementClosingDay
                            ?.let { stringResource(Res.string.account_closing_day, it) }
                            ?: stringResource(Res.string.account_installments_day1),
                        variant = TextVariant.MonoCaption,
                        color = colors.accent,
                    )
                }
                if (account.archived) {
                    Text(
                        text = stringResource(Res.string.account_archived_badge),
                        variant = TextVariant.MonoCaption,
                        color = colors.muted,
                    )
                }
                if (!account.includeInTotal) {
                    Text(
                        text = stringResource(Res.string.account_outside_total),
                        variant = TextVariant.MonoCaption,
                        color = colors.muted,
                    )
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs)) {
            Text(text = stringResource(Res.string.account_balance_today), variant = TextVariant.Kicker)
            MoneyText(
                cents = account.balanceCents,
                currencyCode = account.currency,
                variant = TextVariant.AmountLarge,
            )
        }
        AmountPair(
            startLabel = stringResource(
                Res.string.account_forecast,
                forecastDate?.fromDateToString("dd/MM").orEmpty(),
            ),
            startCents = account.forecastCents,
            endLabel = stringResource(Res.string.account_month_result),
            endCents = monthResultCents,
            currencyCode = account.currency,
            startNote = trend?.let { change ->
                {
                    DeltaLabel(
                        text = change.text,
                        trend = change.trend,
                        description = change.description,
                        positiveWhenUp = true,
                        sensitive = true,
                    )
                }
            },
        )
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
            if (!account.archived) {
                Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
                    Button(
                        modifier = Modifier.weight(1f),
                        text = stringResource(Res.string.account_launch),
                        enabled = !busy,
                        onClick = { onExecuteIntent(AccountDetailIntent.Launch) },
                    )
                    if (canTransfer) {
                        Button(
                            modifier = Modifier.weight(1f),
                            text = stringResource(Res.string.account_transfer),
                            variant = ButtonVariant.Secondary,
                            enabled = !busy,
                            onClick = { onExecuteIntent(AccountDetailIntent.Transfer) },
                        )
                    }
                }
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    text = stringResource(Res.string.account_adjust),
                    variant = ButtonVariant.Secondary,
                    enabled = !busy,
                    onClick = { onExecuteIntent(AccountDetailIntent.OpenAdjust) },
                )
            }
            Button(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(
                    if (account.archived) Res.string.account_unarchive else Res.string.account_archive,
                ),
                variant = ButtonVariant.Secondary,
                loading = busy,
                onClick = { onExecuteIntent(AccountDetailIntent.ToggleArchive) },
            )
            if (hasTransactions) {
                Text(
                    text = stringResource(Res.string.account_has_transactions_hint),
                    variant = TextVariant.Caption,
                    color = colors.muted,
                )
            } else {
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    text = stringResource(Res.string.account_delete),
                    variant = ButtonVariant.Destructive,
                    enabled = !busy,
                    onClick = { onExecuteIntent(AccountDetailIntent.RequestDelete) },
                )
            }
        }
    }
}

private fun LazyListScope.monthEntries(
    uiState: AccountDetailUiState,
    onExecuteIntent: (Intent<AccountDetailIntentReceiver>) -> Unit,
) {
    item(key = "month-title") {
        Text(
            modifier = Modifier.padding(top = VelorTheme.spacing.lg, bottom = VelorTheme.spacing.xs),
            text = stringResource(
                Res.string.account_month_entries,
                uiState.month?.let { monthYearLabel(it) }.orEmpty(),
            ),
            variant = TextVariant.Kicker,
        )
    }
    if (uiState.groupEntries.isNotEmpty()) {
        item(key = "group-header") {
            DayHeader(
                label = stringResource(
                    Res.string.account_group_title,
                    stringArrayResource(Res.array.account_invoice_months)[
                        uiState.groupPurchaseMonth?.month?.ordinal ?: 0
                    ],
                ),
                totalCents = uiState.groupTotalCents,
                currencyCode = uiState.account?.currency ?: DEFAULT_CURRENCY_CODE,
            )
        }
        items(items = uiState.groupEntries, key = { "group-${it.id}" }) { entry ->
            LedgerEntryRow(
                entry = entry,
                showDate = true,
                onPay = { onExecuteIntent(AccountDetailIntent.PayEntry(entry.id)) },
                onMarkPending = { onExecuteIntent(AccountDetailIntent.MarkEntryPending(entry.id)) },
                onClick = { onExecuteIntent(AccountDetailIntent.OpenEntry(entry.id)) },
            )
        }
    }
    if (uiState.monthEntries.isEmpty() && uiState.groupEntries.isEmpty()) {
        item(key = "month-empty") {
            Text(
                modifier = Modifier.padding(vertical = VelorTheme.spacing.md),
                text = stringResource(Res.string.account_month_empty),
                variant = TextVariant.BodySmall,
                color = VelorTheme.colors.muted,
            )
        }
    }
    items(items = uiState.monthEntries, key = { it.id }) { entry ->
        LedgerEntryRow(
            entry = entry,
            onPay = { onExecuteIntent(AccountDetailIntent.PayEntry(entry.id)) },
            onMarkPending = { onExecuteIntent(AccountDetailIntent.MarkEntryPending(entry.id)) },
            onClick = { onExecuteIntent(AccountDetailIntent.OpenEntry(entry.id)) },
        )
    }
}

@Composable
private fun AdjustSheet(
    account: AccountItem?,
    adjust: AdjustState,
    onExecuteIntent: (Intent<AccountDetailIntentReceiver>) -> Unit,
) {
    val currencyCode = account?.currency ?: DEFAULT_CURRENCY_CODE
    AdaptiveSheet(
        title = stringResource(Res.string.account_adjust),
        onDismiss = { onExecuteIntent(AccountDetailIntent.DismissAdjust) },
        actions = {
            Button(
                modifier = Modifier.weight(1f),
                text = stringResource(UiRes.string.cancel),
                variant = ButtonVariant.Secondary,
                onClick = { onExecuteIntent(AccountDetailIntent.DismissAdjust) },
            )
            Button(
                modifier = Modifier.weight(1f),
                text = stringResource(Res.string.account_adjust_confirm),
                enabled = adjust.differenceCents != 0L,
                loading = adjust.saving,
                onClick = { onExecuteIntent(AccountDetailIntent.ConfirmAdjust) },
            )
        },
    ) {
        BalanceAdjustCard(
            bankSigla = account?.sigla.orEmpty(),
            bankLogoUrl = account?.logoUrl,
            velorCents = adjust.currentBalanceCents,
            differenceCents = adjust.shownDifferenceCents,
            currencyCode = currencyCode,
            bankField = { fieldModifier ->
                AmountDisplay(modifier = fieldModifier, amount = adjust.input, currencyCode = currencyCode)
            },
        )
        val signDescription = stringResource(DesignSystemRes.string.amount_entry_sign)
        Keypad(
            extraKey = SIGN_KEY,
            extraKeyDescription = signDescription,
            onKey = { key ->
                onExecuteIntent(
                    AccountDetailIntent.PressAdjustKey(
                        if (key == SIGN_KEY) AmountKey.ToggleSign else AmountKey.Digits(key),
                    ),
                )
            },
            onBackspace = { onExecuteIntent(AccountDetailIntent.PressAdjustKey(AmountKey.Backspace)) },
            onBackspaceLongClick = { onExecuteIntent(AccountDetailIntent.PressAdjustKey(AmountKey.Clear)) },
        )
    }
}

private const val SIGN_KEY = "\u00B1"

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        AccountDetailScreen(
            uiState = AccountDetailUiState(
                status = DetailStatus.Ready,
                forecastDate = LocalDate(2026, 12, 31),
                account = AccountItem(
                    id = "1", sigla = "NU", name = "Nubank", kind = AccountKind.CHECKING, logoUrl = null,
                    institutionName = null, balanceCents = 1245030, forecastCents = 1102000,
                    includeInTotal = true, settlesInstallments = true, archived = false,
                ),
            ),
        )
    }
}
