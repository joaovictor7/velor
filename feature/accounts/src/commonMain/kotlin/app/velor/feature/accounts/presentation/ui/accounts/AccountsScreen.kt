package app.velor.feature.accounts.presentation.ui.accounts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.common.extension.fromDateToString
import app.velor.core.designsystem.component.account.AccountRow
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.header.ScreenHeader
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.skeleton.LedgerRowSkeleton
import app.velor.core.designsystem.component.skeleton.Skeleton
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.ic_add
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.router.model.NavigationModel
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.accounts.presentation.mapper.AccountItem
import app.velor.feature.accounts.presentation.ui.accounts.viewmodel.AccountsIntent
import app.velor.feature.accounts.presentation.ui.accounts.viewmodel.AccountsIntentReceiver
import app.velor.feature.accounts.presentation.ui.accounts.viewmodel.AccountsStatus
import app.velor.feature.accounts.presentation.ui.accounts.viewmodel.AccountsUiEvent
import app.velor.feature.accounts.presentation.ui.accounts.viewmodel.AccountsUiState
import app.velor.feature.accounts.presentation.ui.component.label
import app.velor.feature.accounts.resources.Res
import app.velor.feature.accounts.resources.account_outside_total
import app.velor.feature.accounts.resources.accounts_archived
import app.velor.feature.accounts.resources.accounts_empty_action
import app.velor.feature.accounts.resources.accounts_empty_text
import app.velor.feature.accounts.resources.accounts_empty_title
import app.velor.feature.accounts.resources.accounts_error_text
import app.velor.feature.accounts.resources.accounts_error_title
import app.velor.feature.accounts.resources.accounts_forecast
import app.velor.feature.accounts.resources.accounts_forecast_short
import app.velor.feature.accounts.resources.accounts_new
import app.velor.feature.accounts.resources.accounts_title
import app.velor.feature.accounts.resources.accounts_today
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.ui.resources.Res as UiRes
import app.velor.core.ui.resources.try_again

private val contentMaxWidth = VelorTheme.sizing.maxWidthContent
private const val SKELETON_ROWS = 4

@Composable
internal fun AccountsScreen(
    uiState: AccountsUiState,
    uiEvent: Flow<AccountsUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<AccountsIntentReceiver>) -> Unit = {},
    onNavigate: (NavigationModel) -> Unit = {},
) {
    UiEventsObserver(uiEvent) {
        when (it) {
            is AccountsUiEvent.NavigateTo -> onNavigate(it.navigationModel)
        }
    }
    val newLabel = stringResource(Res.string.accounts_new)
    ContentContainer(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        maxWidth = contentMaxWidth,
        header = {
            ScreenHeader(
                title = stringResource(Res.string.accounts_title),
                actions = {
                    IconButton(onClick = { onExecuteIntent(AccountsIntent.NewAccount) }) {
                        Icon(
                            modifier = Modifier.size(VelorTheme.sizing.iconMd),
                            painter = painterResource(DesignSystemRes.drawable.ic_add),
                            contentDescription = newLabel,
                        )
                    }
                },
            )
        },
    ) {
        Column(
            modifier = Modifier.padding(bottom = VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
        ) {
            when {
                uiState.status == AccountsStatus.Error -> EmptyState(
                    title = stringResource(Res.string.accounts_error_title),
                    text = stringResource(Res.string.accounts_error_text),
                    action = {
                        Button(
                            text = stringResource(UiRes.string.try_again),
                            onClick = { onExecuteIntent(AccountsIntent.Retry) },
                        )
                    },
                )
                uiState.status == AccountsStatus.Loading -> AccountsSkeleton()
                uiState.isEmpty -> EmptyState(
                    title = stringResource(Res.string.accounts_empty_title),
                    text = stringResource(Res.string.accounts_empty_text),
                    action = {
                        Button(
                            text = stringResource(Res.string.accounts_empty_action),
                            onClick = { onExecuteIntent(AccountsIntent.NewAccount) },
                        )
                    },
                )
                else -> AccountsContent(uiState = uiState, onExecuteIntent = onExecuteIntent)
            }
        }
    }
}

@Composable
private fun AccountsContent(
    uiState: AccountsUiState,
    onExecuteIntent: (Intent<AccountsIntentReceiver>) -> Unit,
) {
    val forecastDate = uiState.forecastDate?.fromDateToString("dd/MM").orEmpty()
    Totals(
        balanceCents = uiState.totalBalanceCents,
        forecastCents = uiState.totalForecastCents,
        forecastLabel = stringResource(Res.string.accounts_forecast, forecastDate),
    )
    AccountList(items = uiState.active, forecastDate = uiState.forecastDate, onExecuteIntent = onExecuteIntent)
    if (uiState.archived.isNotEmpty()) {
        Text(
            modifier = Modifier.padding(top = VelorTheme.spacing.xs),
            text = stringResource(Res.string.accounts_archived),
            variant = TextVariant.Kicker,
        )
        AccountList(items = uiState.archived, forecastDate = uiState.forecastDate, onExecuteIntent = onExecuteIntent)
    }
}

@Composable
private fun Totals(balanceCents: Long, forecastCents: Long, forecastLabel: String) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    Row(modifier = Modifier.fillMaxWidth().border(BorderStroke(VelorTheme.stroke.hairline, colors.line), shape)) {
        TotalCell(
            modifier = Modifier.weight(1f),
            label = stringResource(Res.string.accounts_today),
            cents = balanceCents,
        )
        TotalCell(
            modifier = Modifier.weight(1f).drawBehind {
                drawLine(colors.line, Offset.Zero, Offset(0f, size.height), VelorTheme.stroke.hairline.toPx())
            },
            label = forecastLabel,
            cents = forecastCents,
        )
    }
}

@Composable
private fun TotalCell(modifier: Modifier, label: String, cents: Long) {
    Column(
        modifier = modifier.padding(horizontal = VelorTheme.spacing.md, vertical = VelorTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
    ) {
        Text(text = label, variant = TextVariant.Kicker, maxLines = 1)
        MoneyText(cents = cents, variant = TextVariant.AmountMedium)
    }
}

@Composable
private fun AccountList(
    items: List<AccountItem>,
    forecastDate: LocalDate?,
    onExecuteIntent: (Intent<AccountsIntentReceiver>) -> Unit,
) {
    val forecastLabel = stringResource(Res.string.accounts_forecast_short)
    val outsideTotal = stringResource(Res.string.account_outside_total)
    Column {
        items.forEach { item ->
            AccountRow(
                sigla = item.sigla,
                logoUrl = item.logoUrl,
                name = item.name,
                type = listOfNotNull(stringResource(item.kind.label), outsideTotal.takeIf { !item.includeInTotal })
                    .joinToString(" · "),
                balanceCents = item.balanceCents,
                forecastLabel = forecastLabel,
                forecastCents = item.forecastCents,
                onClick = { onExecuteIntent(AccountsIntent.OpenAccount(item.id)) },
            )
        }
    }
}

@Composable
private fun AccountsSkeleton() {
    Skeleton(
        loading = true,
        placeholder = {
            Column {
                repeat(SKELETON_ROWS) { LedgerRowSkeleton(index = it) }
            }
        },
        content = {},
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        AccountsScreen(
            uiState = AccountsUiState(
                status = AccountsStatus.Ready,
                totalBalanceCents = 1245030,
                totalForecastCents = 1102000,
                forecastDate = LocalDate(2026, 12, 31),
                active = listOf(
                    AccountItem(
                        id = "1", sigla = "NU", name = "Nubank", kind = AccountKind.CHECKING, logoUrl = null,
                        institutionName = null, balanceCents = 1245030, forecastCents = 1102000,
                        includeInTotal = true, settlesInstallments = true, archived = false,
                    ),
                ),
            ),
        )
    }
}
