package app.velor.feature.transactions.presentation.ui.edit

import app.velor.feature.transactions.resources.tx_category_search
import app.velor.feature.transactions.resources.tx_category_no_results
import app.velor.core.designsystem.component.textfield.rememberSyncedTextFieldState
import app.velor.core.designsystem.component.textfield.SearchField
import app.velor.core.designsystem.component.category.drawable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.dialog.DateDialog
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.field.FieldError
import app.velor.core.designsystem.component.sheet.AdaptiveSheet
import app.velor.core.designsystem.component.category.CategoryTile
import app.velor.core.designsystem.component.category.CategoryTileItem
import app.velor.core.designsystem.component.category.CategoryTileRow
import app.velor.core.designsystem.component.sigla.Sigla
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.ic_check
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.formatMoney
import app.velor.core.designsystem.resources.money_hidden
import app.velor.core.designsystem.util.HIDDEN_AMOUNT
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.ui.interfaces.Intent
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.InstallmentAmountMode
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryPicker
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntent
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntentReceiver
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditUiState
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.tx_account_picker_from
import app.velor.feature.transactions.resources.tx_account_picker_title
import app.velor.feature.transactions.resources.tx_account_picker_to
import app.velor.feature.transactions.resources.tx_category
import app.velor.feature.transactions.resources.tx_category_error
import app.velor.feature.transactions.resources.tx_category_new
import app.velor.feature.transactions.resources.tx_installment_count
import app.velor.core.designsystem.component.statement.DayOfMonthPicker
import app.velor.feature.transactions.resources.tx_series_day
import app.velor.feature.transactions.resources.tx_series_day_question
import app.velor.feature.transactions.resources.tx_installment_option_spoken
import app.velor.feature.transactions.resources.tx_installment_option_spoken_plain
import app.velor.feature.transactions.resources.tx_installment_option_total
import app.velor.feature.transactions.resources.tx_installment_option_total_hidden
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DesignSystemRes

private const val CATEGORY_COLUMNS = 4

@Composable
internal fun CategoryChoice(
    uiState: TransactionEditUiState,
    requester: BringIntoViewRequester,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val tiles = uiState.categoryTiles
    val label = stringResource(Res.string.tx_category)
    Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        Row {
            key(uiState.categoryStripVersion) {
                CategoryTileRow(
                    modifier = Modifier.weight(1f).semantics { contentDescription = label },
                    items = tiles.map { CategoryTileItem(icon = it.icon, name = it.name) },
                    selectedIndex = tiles.indexOfFirst { it.id == uiState.form.categoryId }.takeIf { it >= 0 },
                    onSelect = { onExecuteIntent(TransactionEditIntent.SelectCategory(tiles[it].id, fromTile = true)) },
                )
            }
            CategoryTileRow(
                modifier = Modifier.width(IntrinsicSize.Min),
                items = emptyList(),
                selectedIndex = null,
                onSelect = {},
                onSeeAll = { onExecuteIntent(TransactionEditIntent.SetPicker(EntryPicker.Category)) },
            )
        }
        val selectedName = uiState.selectedCategory?.name
        if (selectedName != null && LocalDensity.current.fontScale >= ICON_FONT_SCALE_LIMIT) {
            Text(
                modifier = Modifier.clearAndSetSemantics { },
                text = selectedName,
                variant = TextVariant.BodySmall,
                color = VelorTheme.colors.muted,
            )
        }
        if (uiState.categoryError) {
            FieldError(
                modifier = Modifier.bringIntoViewRequester(requester),
                text = stringResource(Res.string.tx_category_error),
            )
        }
    }
}

@Composable
internal fun Overlays(
    uiState: TransactionEditUiState,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val form = uiState.form
    val date = form.date
    if (uiState.datePickerVisible && date != null) {
        DateDialog(
            date = date,
            minDate = uiState.earliestStart,
            maxDate = uiState.today.takeIf { uiState.isAdjustment },
            onConfirm = { onExecuteIntent(TransactionEditIntent.SetDate(it)) },
            onDismiss = { onExecuteIntent(TransactionEditIntent.SetDatePickerVisible(false)) },
        )
    }
    val dismiss = { onExecuteIntent(TransactionEditIntent.SetPicker(null)) }
    when (uiState.picker) {
        EntryPicker.Category -> CategorySheet(uiState = uiState, onExecuteIntent = onExecuteIntent)
        EntryPicker.Account, EntryPicker.From, EntryPicker.To -> {
            val selectedId = if (uiState.picker == EntryPicker.To) form.counterAccountId else form.accountId
            val title = when (uiState.picker) {
                EntryPicker.From -> Res.string.tx_account_picker_from
                EntryPicker.To -> Res.string.tx_account_picker_to
                else -> Res.string.tx_account_picker_title
            }
            AdaptiveSheet(title = stringResource(title), onDismiss = dismiss, scrollable = false) {
                Column(modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    uiState.pickableAccounts.forEach { account ->
                        PickerRow(
                            mark = { Sigla(text = account.sigla, imageUrl = uiState.logoUrl(account)) },
                            name = account.name,
                            detail = account.currency.takeIf { uiState.showsCurrencyInPicker },
                            selected = account.id == selectedId,
                            onClick = { onExecuteIntent(TransactionEditIntent.SelectAccount(account.id)) },
                        )
                    }
                }
            }
        }
        EntryPicker.Installments -> AdaptiveSheet(
            title = stringResource(Res.string.tx_installment_count),
            onDismiss = dismiss,
            scrollable = false,
        ) {
            InstallmentOptions(
                modifier = Modifier.weight(1f, fill = false),
                uiState = uiState,
                onExecuteIntent = onExecuteIntent,
            )
        }
        EntryPicker.Day -> AdaptiveSheet(
            title = stringResource(Res.string.tx_series_day),
            onDismiss = dismiss,
        ) {
            DayOfMonthPicker(
                question = stringResource(Res.string.tx_series_day_question),
                selectedDay = form.dayOfMonth,
                onSelect = { onExecuteIntent(TransactionEditIntent.SelectDayOfMonth(it)) },
            )
        }
        null -> if (uiState.optionsOpen && !uiState.datePickerVisible && uiState.canRepeat) {
            EntryOptionsSheet(uiState = uiState, onExecuteIntent = onExecuteIntent)
        }
    }
}

@Composable
private fun CategorySheet(
    uiState: TransactionEditUiState,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val queryState = rememberSyncedTextFieldState(uiState.categoryQuery) {
        onExecuteIntent(TransactionEditIntent.SetCategoryQuery(it))
    }
    AdaptiveSheet(
        title = stringResource(Res.string.tx_category),
        onDismiss = { onExecuteIntent(TransactionEditIntent.SetPicker(null)) },
        scrollable = false,
        actions = {
            Button(
                modifier = Modifier.weight(1f),
                text = stringResource(Res.string.tx_category_new),
                variant = ButtonVariant.Secondary,
                onClick = { onExecuteIntent(TransactionEditIntent.CreateCategory) },
            )
        },
    ) {
        SearchField(
            modifier = Modifier.fillMaxWidth(),
            state = queryState,
            placeholderText = stringResource(Res.string.tx_category_search),
        )
        val categories = uiState.pickerCategories
        if (categories.isEmpty()) {
            Text(
                modifier = Modifier.padding(vertical = VelorTheme.spacing.md),
                text = stringResource(Res.string.tx_category_no_results),
                variant = TextVariant.BodySmall,
                color = VelorTheme.colors.muted,
            )
        }
        LazyVerticalGrid(
            modifier = Modifier.weight(1f, fill = false).selectableGroup(),
            columns = GridCells.Fixed(CATEGORY_COLUMNS),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            items(items = categories, key = { it.id }) { category ->
                CategoryTile(
                    icon = category.icon.drawable(),
                    name = category.name,
                    selected = category.id == uiState.form.categoryId,
                    onClick = { onExecuteIntent(TransactionEditIntent.SelectCategory(category.id)) },
                )
            }
        }
    }
}

@Composable
private fun InstallmentOptions(
    modifier: Modifier = Modifier,
    uiState: TransactionEditUiState,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val form = uiState.form
    val first = FinanceLimits.INSTALLMENTS_MIN
    val total = FinanceLimits.INSTALLMENTS_MAX - first + 1
    val selected = form.installmentCountValue
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = ((selected ?: first) - first - 1).coerceIn(0, total - 1),
    )
    val perInstallment = form.installmentMode == InstallmentAmountMode.PerInstallment
    val masked = LocalPrivacy.current && form.amount.prefilled
    val hiddenLabel = stringResource(DesignSystemRes.string.money_hidden)
    LazyColumn(modifier = modifier, state = listState) {
        items(total) { index ->
            val count = first + index
            val plan = (form.copy(installmentCount = count.toString()).installmentPlan() as? FinanceResult.Success)
                ?.value
            val cents = plan?.let { if (perInstallment) it.totalCents else it.parts.last() }
            var detail: String? = null
            var spoken = stringResource(Res.string.tx_installment_option_spoken_plain, count)
            if (cents != null) {
                val shown = if (masked) HIDDEN_AMOUNT else formatMoney(cents, uiState.currency)
                val said = when {
                    !perInstallment -> if (masked) hiddenLabel else shown
                    masked -> stringResource(Res.string.tx_installment_option_total_hidden)
                    else -> stringResource(Res.string.tx_installment_option_total, shown)
                }
                detail = if (perInstallment) stringResource(Res.string.tx_installment_option_total, shown) else shown
                spoken = stringResource(Res.string.tx_installment_option_spoken, count, said)
            }
            PickerRow(
                name = "$count$TIMES_SIGN",
                detail = detail,
                spoken = spoken,
                selected = count == selected,
                onClick = {
                    onExecuteIntent(TransactionEditIntent.SetInstallmentCount(count.toString()))
                    onExecuteIntent(TransactionEditIntent.SetPicker(null))
                },
            )
        }
    }
}

@Composable
private fun PickerRow(
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
    mark: (@Composable () -> Unit)? = null,
    detail: String? = null,
    spoken: String? = null,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .semantics { spoken?.let { contentDescription = it } }
                .defaultMinSize(minHeight = VelorTheme.sizing.controlLg)
                .padding(vertical = VelorTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            if (mark != null) Box(modifier = Modifier.clearAndSetSemantics {}) { mark() }
            val readerless = if (spoken != null) Modifier.clearAndSetSemantics {} else Modifier
            Text(modifier = Modifier.weight(1f).then(readerless), text = name, variant = TextVariant.BodyMedium)
            if (detail != null) {
                Text(
                    modifier = readerless,
                    text = detail,
                    variant = TextVariant.BodyMedium,
                    color = VelorTheme.colors.muted,
                )
            }
            if (selected) {
                Icon(
                    modifier = Modifier.size(VelorTheme.sizing.iconMd),
                    painter = painterResource(DesignSystemRes.drawable.ic_check),
                    contentDescription = null,
                )
            }
        }
        Divider()
    }
}
