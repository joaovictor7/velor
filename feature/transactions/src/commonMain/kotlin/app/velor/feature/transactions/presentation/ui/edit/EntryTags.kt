package app.velor.feature.transactions.presentation.ui.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import app.velor.core.designsystem.component.field.FieldError
import app.velor.core.designsystem.component.field.SelectField
import app.velor.core.designsystem.component.list.CheckListRow
import app.velor.core.designsystem.component.list.ListRow
import app.velor.core.designsystem.component.sheet.AdaptiveSheet
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.component.textfield.SearchField
import app.velor.core.designsystem.component.textfield.rememberCapitalizedTextFieldState
import app.velor.core.designsystem.component.textfield.textLimit
import app.velor.core.designsystem.resources.ic_add
import app.velor.core.designsystem.resources.ic_hash
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.ui.interfaces.Intent
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.EntryPicker
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TagProblem
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntent
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditIntentReceiver
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.TransactionEditUiState
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.tx_tags
import app.velor.feature.transactions.resources.tx_tags_count
import app.velor.feature.transactions.resources.tx_tags_create
import app.velor.feature.transactions.resources.tx_tags_create_failed
import app.velor.feature.transactions.resources.tx_tags_empty_text
import app.velor.feature.transactions.resources.tx_tags_empty_title
import app.velor.feature.transactions.resources.tx_tags_limit
import app.velor.feature.transactions.resources.tx_tags_none
import app.velor.feature.transactions.resources.tx_tags_none_spoken
import app.velor.feature.transactions.resources.tx_tags_search
import app.velor.feature.transactions.resources.tx_tags_whole_purchase
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DesignSystemRes

private val tagNameInput = textLimit(FinanceLimits.NAME_MAX_LENGTH)

@Composable
internal fun TagsField(
    uiState: TransactionEditUiState,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val names = uiState.chosenTags.map { it.name }
    val joined = names.joinToString()
    val focusManager = LocalFocusManager.current
    SelectField(
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(Res.string.tx_tags),
        value = when (names.size) {
            0 -> stringResource(Res.string.tx_tags_none)
            1 -> names.first()
            else -> stringResource(Res.string.tx_tags_count, names.size, joined)
        },
        spokenValue = joined.ifEmpty { stringResource(Res.string.tx_tags_none_spoken) },
        icon = DesignSystemRes.drawable.ic_hash,
        enabled = !uiState.saving,
        onClick = {
            focusManager.clearFocus()
            onExecuteIntent(TransactionEditIntent.SetPicker(EntryPicker.Tags))
        },
    )
}

@Composable
internal fun TagsSheet(
    uiState: TransactionEditUiState,
    onExecuteIntent: (Intent<TransactionEditIntentReceiver>) -> Unit,
) {
    val query = rememberCapitalizedTextFieldState(uiState.tagQuery) {
        onExecuteIntent(TransactionEditIntent.SetTagQuery(it))
    }
    AdaptiveSheet(
        title = stringResource(Res.string.tx_tags),
        subtitle = if (uiState.series?.installment == true) {
            stringResource(Res.string.tx_tags_whole_purchase)
        } else {
            null
        },
        onDismiss = { onExecuteIntent(TransactionEditIntent.SetPicker(null)) },
        scrollable = false,
    ) {
        SearchField(
            modifier = Modifier.fillMaxWidth(),
            state = query.state,
            inputTransformation = tagNameInput,
            placeholderText = stringResource(Res.string.tx_tags_search),
        )
        uiState.tagProblem?.let { problem ->
            FieldError(
                text = when (problem) {
                    TagProblem.Limit ->
                        stringResource(Res.string.tx_tags_limit, FinanceLimits.MAX_TAGS_PER_ITEM)
                    TagProblem.CreateFailed -> stringResource(Res.string.tx_tags_create_failed)
                },
            )
        }
        val creatable = uiState.creatableTagName
        LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
            items(items = uiState.pickerTags, key = { it.id }) { tag ->
                CheckListRow(
                    title = tag.name,
                    checked = tag.id in uiState.form.tagIds,
                    onCheckedChange = { onExecuteIntent(TransactionEditIntent.ToggleTag(tag.id)) },
                )
            }
            if (creatable != null) {
                item {
                    ListRow(
                        title = stringResource(Res.string.tx_tags_create, creatable),
                        icon = DesignSystemRes.drawable.ic_add,
                        enabled = !uiState.creatingTag,
                        onClick = { onExecuteIntent(TransactionEditIntent.CreateTag) },
                    )
                }
            }
            if (uiState.tags.isEmpty() && creatable == null) {
                item { NoTags() }
            }
        }
    }
}

@Composable
private fun NoTags() {
    Column(
        modifier = Modifier.padding(vertical = VelorTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
    ) {
        Text(text = stringResource(Res.string.tx_tags_empty_title), variant = TextVariant.BodyMedium)
        Text(
            text = stringResource(Res.string.tx_tags_empty_text),
            variant = TextVariant.BodySmall,
            color = VelorTheme.colors.muted,
        )
    }
}
