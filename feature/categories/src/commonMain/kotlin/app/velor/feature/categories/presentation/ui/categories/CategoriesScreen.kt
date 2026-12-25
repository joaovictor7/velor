package app.velor.feature.categories.presentation.ui.categories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.badge.UnsentBadge
import app.velor.core.designsystem.component.badge.unsentState
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.header.ScreenHeader
import app.velor.core.designsystem.component.list.ListRow
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.segmented.SegmentedControl
import app.velor.core.designsystem.component.category.CategoryBadge
import app.velor.core.designsystem.component.skeleton.InfoRowSkeleton
import app.velor.core.designsystem.component.skeleton.Skeleton
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.ic_add
import app.velor.core.designsystem.resources.ic_chevron_right
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.CategoryIcon
import app.velor.core.router.model.NavigationModel
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.resources.try_again
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.categories.presentation.mapper.CategoryItem
import app.velor.feature.categories.presentation.ui.categories.viewmodel.CategoriesIntent
import app.velor.feature.categories.presentation.ui.categories.viewmodel.CategoriesIntentReceiver
import app.velor.feature.categories.presentation.ui.categories.viewmodel.CategoriesStatus
import app.velor.feature.categories.presentation.ui.categories.viewmodel.CategoriesUiEvent
import app.velor.feature.categories.presentation.ui.categories.viewmodel.CategoriesUiState
import app.velor.feature.categories.resources.categories_empty_action
import app.velor.feature.categories.resources.categories_empty_text
import app.velor.feature.categories.resources.categories_empty_title
import app.velor.feature.categories.resources.categories_error_text
import app.velor.feature.categories.resources.categories_error_title
import app.velor.feature.categories.resources.categories_footer
import app.velor.feature.categories.resources.categories_new
import app.velor.feature.categories.resources.categories_tab_expense
import app.velor.feature.categories.resources.categories_tab_income
import app.velor.feature.categories.resources.categories_title
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import app.velor.feature.categories.resources.Res
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.ui.resources.Res as UiRes

private const val SKELETON_ROWS = 6
private val flowOrder = listOf(CategoryFlow.EXPENSE, CategoryFlow.INCOME)

@Composable
internal fun CategoriesScreen(
    uiState: CategoriesUiState,
    uiEvent: Flow<CategoriesUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<CategoriesIntentReceiver>) -> Unit = {},
    onNavigate: (NavigationModel) -> Unit = {},
    onBack: () -> Unit = {},
) {
    UiEventsObserver(uiEvent) {
        when (it) {
            is CategoriesUiEvent.NavigateTo -> onNavigate(it.navigationModel)
        }
    }
    val newLabel = stringResource(Res.string.categories_new)
    AppScaffold(
        topBar = {
            ContentContainer(
                maxWidth = VelorTheme.sizing.maxWidthContent,
                header = {
                    ScreenHeader(
                        title = stringResource(Res.string.categories_title),
                        compact = true,
                        onBack = onBack,
                        actions = {
                            IconButton(onClick = { onExecuteIntent(CategoriesIntent.NewCategory) }) {
                                Icon(
                                    modifier = Modifier.size(VelorTheme.sizing.iconMd),
                                    painter = painterResource(DesignSystemRes.drawable.ic_add),
                                    contentDescription = newLabel,
                                )
                            }
                        },
                    )
                },
            )
        },
    ) {
        ContentContainer(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            maxWidth = VelorTheme.sizing.maxWidthContent,
        ) {
            Column(
                modifier = Modifier.padding(bottom = VelorTheme.spacing.md),
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
            ) {
                when (uiState.status) {
                    CategoriesStatus.Error -> EmptyState(
                        title = stringResource(Res.string.categories_error_title),
                        text = stringResource(Res.string.categories_error_text),
                        action = {
                            Button(
                                text = stringResource(UiRes.string.try_again),
                                onClick = { onExecuteIntent(CategoriesIntent.Retry) },
                            )
                        },
                    )
                    CategoriesStatus.Loading -> {
                        FlowSelector(flow = uiState.flow, onExecuteIntent = onExecuteIntent)
                        CategoriesSkeleton()
                    }
                    CategoriesStatus.Ready -> CategoriesContent(uiState = uiState, onExecuteIntent = onExecuteIntent)
                }
            }
        }
    }
}

@Composable
private fun CategoriesContent(
    uiState: CategoriesUiState,
    onExecuteIntent: (Intent<CategoriesIntentReceiver>) -> Unit,
) {
    FlowSelector(flow = uiState.flow, onExecuteIntent = onExecuteIntent)
    val visible = uiState.visible
    if (visible.isEmpty()) {
        EmptyState(
            title = stringResource(Res.string.categories_empty_title),
            text = stringResource(Res.string.categories_empty_text),
            action = {
                Button(
                    text = stringResource(Res.string.categories_empty_action),
                    onClick = { onExecuteIntent(CategoriesIntent.NewCategory) },
                )
            },
        )
    } else {
        Column {
            visible.forEach { item ->
                CategoryRow(item = item) { onExecuteIntent(CategoriesIntent.OpenCategory(item.id)) }
            }
        }
        Text(
            text = stringResource(Res.string.categories_footer),
            variant = TextVariant.BodySmall,
            color = VelorTheme.colors.muted,
        )
    }
}

@Composable
private fun FlowSelector(flow: CategoryFlow, onExecuteIntent: (Intent<CategoriesIntentReceiver>) -> Unit) {
    SegmentedControl(
        modifier = Modifier.fillMaxWidth(),
        options = listOf(
            stringResource(Res.string.categories_tab_expense),
            stringResource(Res.string.categories_tab_income),
        ),
        selectedIndex = flowOrder.indexOf(flow),
        onSelect = { onExecuteIntent(CategoriesIntent.SelectFlow(flowOrder[it])) },
    )
}

@Composable
private fun CategoryRow(item: CategoryItem, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = VelorTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        UnsentBadge(unsent = item.unsent) { CategoryBadge(icon = item.icon) }
        ListRow(
            modifier = Modifier.weight(1f).unsentState(item.unsent),
            title = item.name,
            onClick = onClick,
            trailing = {
                Icon(
                    modifier = Modifier.size(VelorTheme.sizing.iconSm),
                    painter = painterResource(DesignSystemRes.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = VelorTheme.colors.muted,
                )
            },
        )
    }
}

@Composable
private fun CategoriesSkeleton() {
    Skeleton(
        loading = true,
        placeholder = {
            Column {
                repeat(SKELETON_ROWS) { InfoRowSkeleton(index = it, withChevron = true) }
            }
        },
        content = {},
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        CategoriesScreen(
            uiState = CategoriesUiState(
                status = CategoriesStatus.Ready,
                categories = listOf(
                    CategoryItem(
                        id = "1",
                        icon = CategoryIcon.FOOD,
                        name = "Alimentação",
                        flow = CategoryFlow.EXPENSE,
                        isProtected = false,
                        unsent = true,
                    ),
                    CategoryItem("2", CategoryIcon.OTHER, "Outros", CategoryFlow.EXPENSE, isProtected = true),
                ),
            ),
        )
    }
}

@Composable
@PreviewLightDark
private fun LoadingPreview() {
    VelorTheme {
        CategoriesScreen(uiState = CategoriesUiState())
    }
}
