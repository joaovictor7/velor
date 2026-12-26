package app.velor.feature.accounts.presentation.ui.detail

import app.velor.feature.accounts.resources.account_installments_count
import app.velor.feature.accounts.resources.account_installments_month
import app.velor.feature.accounts.resources.account_installments_statement
import app.velor.feature.accounts.resources.account_month_description
import app.velor.feature.accounts.resources.account_pick_month
import app.velor.feature.accounts.resources.account_entries
import org.jetbrains.compose.resources.pluralStringResource
import kotlinx.datetime.yearMonth
import kotlinx.datetime.YearMonth
import app.velor.feature.accounts.presentation.ui.detail.viewmodel.MonthInstallments
import app.velor.core.designsystem.resources.ic_invoice
import app.velor.core.designsystem.util.shortMonthLabel
import app.velor.core.designsystem.component.list.ListRow
import app.velor.core.designsystem.component.header.MonthSwitcher
import app.velor.core.designsystem.component.header.MonthPicker
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.account.BalanceAdjustCard
import app.velor.core.designsystem.component.account.label
import app.velor.core.designsystem.component.amount.AmountDisplay
import app.velor.core.designsystem.component.badge.UnsentBadge
import app.velor.core.designsystem.component.badge.UnsentNote
import app.velor.core.designsystem.component.delta.DeltaLabel
import app.velor.core.designsystem.component.keypad.Keypad
import app.velor.core.designsystem.component.ledger.OverduePaymentDialog
import app.velor.core.designsystem.component.skeleton.AmountPairSkeleton
import app.velor.core.designsystem.component.skeleton.DetailHeaderSkeleton
import app.velor.core.designsystem.component.skeleton.SkeletonBox
import app.velor.core.domain.finance.model.AmountKey
import app.velor.core.designsystem.component.button.ActionTileItem
import app.velor.core.designsystem.component.button.ActionTileRow
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.card.AmountPair
import app.velor.core.designsystem.component.ledger.DayHeader
import app.velor.core.designsystem.component.ledger.LedgerEntryRow
import app.velor.core.designsystem.util.fullMonthName
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.header.DetailHeader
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
import app.velor.core.designsystem.resources.ic_add
import app.velor.core.designsystem.resources.ic_adjust
import app.velor.core.designsystem.resources.ic_edit
import app.velor.core.designsystem.resources.ic_transfer
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.usecase.OverduePayment
import app.velor.core.router.model.NavigationModel
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.accounts.presentation.mapper.AccountItem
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
import app.velor.feature.accounts.resources.account_archived_badge
import app.velor.feature.accounts.resources.account_balance_today
import app.velor.feature.accounts.resources.account_detail_title
import app.velor.feature.accounts.resources.account_edit
import app.velor.feature.accounts.resources.account_forecast
import app.velor.feature.accounts.resources.account_group_title
import app.velor.feature.accounts.resources.account_launch
import app.velor.feature.accounts.resources.account_month_empty
import app.velor.feature.accounts.resources.account_month_result
import app.velor.feature.accounts.resources.account_transfer
import app.velor.feature.accounts.resources.account_closing_day
import app.velor.feature.accounts.resources.account_not_found
import app.velor.feature.accounts.resources.account_outside_total
import app.velor.feature.accounts.resources.account_unarchive
import app.velor.feature.accounts.resources.accounts_error_text
import app.velor.feature.accounts.resources.accounts_error_title
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.amount_entry_sign
import app.velor.core.ui.resources.cancel
import app.velor.core.ui.resources.try_again
import app.velor.core.designsystem.util.dayMonthText
import app.velor.core.designsystem.util.monthInSentence
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.ui.resources.Res as UiRes

private const val ACTION_COUNT = 3
private const val SKELETON_ROWS = 3
private val actionHeight = 64.dp
private val entriesTitleWidth = 96.dp
private val monthSwitcherWidth = 148.dp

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
    BackInterceptor(enabled = uiState.busy, onBack = {})
    val editLabel = stringResource(Res.string.account_edit)
    var pickingMonth by rememberSaveable { mutableStateOf(false) }
    AppScaffold(
        topBar = {
            ContentContainer(
                maxWidth = VelorTheme.sizing.maxWidthContent,
                header = {
                    DetailHeader(
                        title = stringResource(Res.string.account_detail_title),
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
            maxWidth = VelorTheme.sizing.maxWidthContent,
        ) {
            when (uiState.status) {
                DetailStatus.Loading -> Skeleton(
                    loading = true,
                    placeholder = { AccountDetailSkeleton() },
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
                                canTransfer = uiState.canTransfer,
                                busy = uiState.busy,
                                onExecuteIntent = onExecuteIntent,
                            )
                        }
                        monthEntries(
                            uiState = uiState,
                            onExecuteIntent = onExecuteIntent,
                            onPickMonth = { pickingMonth = true },
                        )
                    }
                }
            }
        }
    }
    uiState.adjust?.let { adjust ->
        AdjustSheet(account = uiState.account, adjust = adjust, onExecuteIntent = onExecuteIntent)
    }
    val shownMonth = uiState.month
    val today = uiState.today
    if (pickingMonth && uiState.status == DetailStatus.Ready && shownMonth != null && today != null) {
        AdaptiveSheet(title = stringResource(Res.string.account_pick_month), onDismiss = { pickingMonth = false }) {
            MonthPicker(
                selected = shownMonth,
                current = today.yearMonth,
                onSelect = {
                    pickingMonth = false
                    onExecuteIntent(AccountDetailIntent.SelectMonth(it))
                },
            )
        }
    }
    val overdue = uiState.overduePayment
    val paymentToday = uiState.today
    if (overdue != null && paymentToday != null) {
        OverduePaymentDialog(
            entry = overdue,
            today = paymentToday,
            onDatePaid = { onExecuteIntent(AccountDetailIntent.ConfirmOverduePayment(OverduePayment.ON_ITS_DATE)) },
            onToday = { onExecuteIntent(AccountDetailIntent.ConfirmOverduePayment(OverduePayment.TODAY)) },
            onDismiss = { onExecuteIntent(AccountDetailIntent.DismissOverduePayment) },
        )
    }
}

@Composable
private fun DetailContent(
    account: AccountItem,
    forecastDate: LocalDate?,
    monthResultCents: Long,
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
            UnsentBadge(unsent = account.unsent) {
                Sigla(text = account.sigla, size = SiglaSize.Large, imageUrl = account.logoUrl)
            }
            Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs)) {
                Text(text = account.name, variant = TextVariant.Title)
                Text(
                    text = account.kind.label(),
                    variant = TextVariant.BodySmall,
                    color = colors.muted,
                )
                account.statementClosingDay?.let { day ->
                    Text(
                        text = stringResource(Res.string.account_closing_day, day),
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
        if (account.unsent) UnsentNote()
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
                forecastDate?.let { dayMonthText(it) }.orEmpty(),
            ),
            startCents = account.forecastCents,
            endLabel = stringResource(Res.string.account_month_result),
            endCents = monthResultCents,
            currencyCode = account.currency,
            endSigned = true,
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
        if (account.archived) {
            Button(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(Res.string.account_unarchive),
                variant = ButtonVariant.Secondary,
                loading = busy,
                onClick = { onExecuteIntent(AccountDetailIntent.ToggleArchive) },
            )
        } else {
            ActionTileRow(
                items = listOfNotNull(
                    ActionTileItem(
                        text = stringResource(Res.string.account_launch),
                        icon = DesignSystemRes.drawable.ic_add,
                        primary = true,
                        enabled = !busy,
                        onClick = { onExecuteIntent(AccountDetailIntent.Launch) },
                    ),
                    ActionTileItem(
                        text = stringResource(Res.string.account_transfer),
                        icon = DesignSystemRes.drawable.ic_transfer,
                        enabled = !busy,
                        onClick = { onExecuteIntent(AccountDetailIntent.Transfer) },
                    ).takeIf { canTransfer },
                    ActionTileItem(
                        text = stringResource(Res.string.account_adjust),
                        icon = DesignSystemRes.drawable.ic_adjust,
                        enabled = !busy,
                        onClick = { onExecuteIntent(AccountDetailIntent.OpenAdjust) },
                    ),
                ),
            )
        }
    }
}

@Composable
private fun AccountDetailSkeleton() {
    Column {
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.lg)) {
            DetailHeaderSkeleton()
            AmountPairSkeleton(startNote = true)
            Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
                repeat(ACTION_COUNT) {
                    SkeletonBox(
                        modifier = Modifier.weight(1f),
                        height = actionHeight,
                        shape = RoundedCornerShape(VelorTheme.radius.large),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = VelorTheme.spacing.lg, bottom = VelorTheme.spacing.xs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SkeletonBox(width = entriesTitleWidth, height = VelorTheme.spacing.sm)
            SkeletonBox(
                width = monthSwitcherWidth,
                height = VelorTheme.sizing.controlMd,
                shape = RoundedCornerShape(VelorTheme.radius.medium),
            )
        }
        repeat(SKELETON_ROWS) { LedgerRowSkeleton(index = it) }
    }
}

private fun LazyListScope.monthEntries(
    uiState: AccountDetailUiState,
    onExecuteIntent: (Intent<AccountDetailIntentReceiver>) -> Unit,
    onPickMonth: () -> Unit,
) {
    item(key = "month-title") {
        MonthTitle(
            month = uiState.month,
            currentYear = uiState.today?.year,
            onExecuteIntent = onExecuteIntent,
            onPickMonth = onPickMonth,
        )
    }
    uiState.installments?.let { installments ->
        item(key = "month-installments") {
            InstallmentsRow(
                installments = installments,
                currencyCode = uiState.account?.currency ?: DEFAULT_CURRENCY_CODE,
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
    itemsIndexed(items = uiState.monthEntries, key = { _, it -> it.id }) { index, entry ->
        val beforeGroup = index == uiState.monthEntries.lastIndex && uiState.groupEntries.isNotEmpty()
        LedgerEntryRow(
            modifier = if (beforeGroup) Modifier.padding(bottom = VelorTheme.spacing.lg) else Modifier,
            entry = entry,
            divider = !beforeGroup,
            onPay = { onExecuteIntent(AccountDetailIntent.PayEntry(entry.id)) },
            onMarkPending = { onExecuteIntent(AccountDetailIntent.MarkEntryPending(entry.id)) },
            onClick = { onExecuteIntent(AccountDetailIntent.OpenEntry(entry.id)) },
        )
    }
    if (uiState.groupEntries.isNotEmpty()) {
        item(key = "group-header") {
            DayHeader(
                label = stringResource(
                    Res.string.account_group_title,
                    uiState.groupPurchaseMonth?.let { monthInSentence(it) }.orEmpty(),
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
}

@Composable
private fun MonthTitle(
    month: YearMonth?,
    currentYear: Int?,
    onExecuteIntent: (Intent<AccountDetailIntentReceiver>) -> Unit,
    onPickMonth: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = VelorTheme.spacing.lg, bottom = VelorTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = stringResource(Res.string.account_entries),
            variant = TextVariant.Kicker,
        )
        if (month != null) {
            MonthSwitcher(
                compact = true,
                label = shortMonthLabel(month, currentYear),
                onPrevious = { onExecuteIntent(AccountDetailIntent.PreviousMonth) },
                onNext = { onExecuteIntent(AccountDetailIntent.NextMonth) },
                onLabelClick = onPickMonth,
                labelDescription = stringResource(
                    Res.string.account_month_description,
                    fullMonthName(month.month.ordinal + 1),
                    month.year,
                ),
            )
        }
    }
}

@Composable
private fun InstallmentsRow(installments: MonthInstallments, currencyCode: String) {
    ListRow(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        title = stringResource(
            if (installments.onStatement) {
                Res.string.account_installments_statement
            } else {
                Res.string.account_installments_month
            },
        ),
        subtitle = pluralStringResource(
            Res.plurals.account_installments_count,
            installments.count,
            installments.count,
        ),
        icon = DesignSystemRes.drawable.ic_invoice,
        trailing = {
            MoneyText(cents = installments.totalCents, currencyCode = currencyCode, variant = TextVariant.AmountSmall)
        },
    )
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
                    includeInTotal = true, statementClosingDay = 25, archived = false,
                ),
            ),
        )
    }
}

@Composable
@PreviewLightDark
private fun LoadingPreview() {
    VelorTheme {
        AccountDetailScreen(uiState = AccountDetailUiState())
    }
}
