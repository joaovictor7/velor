package app.velor.feature.categories.presentation.ui.tags

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.badge.UnsentBadge
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.empty.ErrorState
import app.velor.core.designsystem.component.header.ScreenHeader
import app.velor.core.designsystem.component.icontile.IconTile
import app.velor.core.designsystem.component.list.ListRow
import app.velor.core.designsystem.component.scaffold.AppScaffold
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.component.skeleton.CategoryRowSkeleton
import app.velor.core.designsystem.component.skeleton.Skeleton
import app.velor.core.designsystem.resources.ic_add
import app.velor.core.designsystem.resources.ic_chevron_right
import app.velor.core.designsystem.resources.ic_hash
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.router.model.NavigationModel
import app.velor.core.ui.interfaces.Intent
import app.velor.core.ui.util.UiEventsObserver
import app.velor.feature.categories.presentation.ui.tags.viewmodel.TagItem
import app.velor.feature.categories.presentation.ui.tags.viewmodel.TagsIntent
import app.velor.feature.categories.presentation.ui.tags.viewmodel.TagsIntentReceiver
import app.velor.feature.categories.presentation.ui.tags.viewmodel.TagsStatus
import app.velor.feature.categories.presentation.ui.tags.viewmodel.TagsUiEvent
import app.velor.feature.categories.presentation.ui.tags.viewmodel.TagsUiState
import app.velor.feature.categories.resources.Res
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.feature.categories.resources.tags_empty_text
import app.velor.feature.categories.resources.tags_empty_title
import app.velor.feature.categories.resources.tags_error_text
import app.velor.feature.categories.resources.tags_error_title
import app.velor.feature.categories.resources.tags_new
import app.velor.feature.categories.resources.tags_title
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val SKELETON_ROWS = 6

@Composable
internal fun TagsScreen(
    uiState: TagsUiState,
    uiEvent: Flow<TagsUiEvent> = emptyFlow(),
    onExecuteIntent: (Intent<TagsIntentReceiver>) -> Unit = {},
    onNavigate: (NavigationModel) -> Unit = {},
    onBack: () -> Unit = {},
) {
    UiEventsObserver(uiEvent) {
        when (it) {
            is TagsUiEvent.NavigateTo -> onNavigate(it.navigationModel)
        }
    }
    val newLabel = stringResource(Res.string.tags_new)
    AppScaffold(
        topBar = {
            ContentContainer(
                maxWidth = VelorTheme.sizing.maxWidthContent,
                header = {
                    ScreenHeader(
                        title = stringResource(Res.string.tags_title),
                        compact = true,
                        onBack = onBack,
                        actions = {
                            IconButton(onClick = { onExecuteIntent(TagsIntent.NewTag) }) {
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
            Column(modifier = Modifier.padding(bottom = VelorTheme.spacing.md)) {
                when (uiState.status) {
                    TagsStatus.Error -> ErrorState(
                        title = stringResource(Res.string.tags_error_title),
                        text = stringResource(Res.string.tags_error_text),
                        onRetry = { onExecuteIntent(TagsIntent.Retry) },
                    )
                    TagsStatus.Loading -> TagsSkeleton()
                    TagsStatus.Ready -> TagsContent(uiState = uiState, onExecuteIntent = onExecuteIntent)
                }
            }
        }
    }
}

@Composable
private fun TagsContent(uiState: TagsUiState, onExecuteIntent: (Intent<TagsIntentReceiver>) -> Unit) {
    if (uiState.tags.isEmpty()) {
        EmptyState(
            title = stringResource(Res.string.tags_empty_title),
            text = stringResource(Res.string.tags_empty_text),
            action = {
                Button(
                    text = stringResource(Res.string.tags_new),
                    onClick = { onExecuteIntent(TagsIntent.NewTag) },
                )
            },
        )
    } else {
        uiState.tags.forEach { item ->
            TagRow(item = item) { onExecuteIntent(TagsIntent.OpenTag(item.id)) }
        }
    }
}

@Composable
private fun TagRow(item: TagItem, onClick: () -> Unit) {
    ListRow(
        title = item.name,
        onClick = onClick,
        unsent = item.unsent,
        leading = { UnsentBadge(unsent = item.unsent) { IconTile(icon = DesignSystemRes.drawable.ic_hash) } },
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

@Composable
private fun TagsSkeleton() {
    Skeleton(
        loading = true,
        placeholder = {
            Column {
                repeat(SKELETON_ROWS) { CategoryRowSkeleton(index = it) }
            }
        },
        content = {},
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        TagsScreen(
            uiState = TagsUiState(
                status = TagsStatus.Ready,
                tags = listOf(TagItem("1", "Viagem França 2026", unsent = true), TagItem("2", "Trabalho")),
            ),
        )
    }
}

@Composable
@PreviewLightDark
private fun LoadingPreview() {
    VelorTheme {
        TagsScreen(uiState = TagsUiState())
    }
}
