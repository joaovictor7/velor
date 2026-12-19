package app.velor.feature.root.presentation.ui.root.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.empty.EmptyState
import app.velor.core.designsystem.component.header.ScreenHeader
import app.velor.core.designsystem.component.scaffold.ContentContainer
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.resources.ic_config_filled
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.core.router.enums.RootTabSlot
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.extension.navigateTo
import app.velor.core.router.navkey.settings.SettingsNavKey
import app.velor.core.router.navstack.LocalMainNavBackStack
import app.velor.feature.root.resources.Res
import app.velor.feature.root.resources.root_placeholder_text
import app.velor.feature.root.resources.root_placeholder_title
import app.velor.core.ui.resources.settings
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DesignSystemRes
import app.velor.core.ui.resources.Res as UiRes

@Composable
internal fun PlaceholderScreen(slot: RootTabSlot) {
    val mainBackStack = LocalMainNavBackStack.current
    PlaceholderContent(
        slot = slot,
        showSettings = slot == RootTabSlot.HOME && LocalWindowWidthClass.current == WindowWidthClass.Compact,
        onOpenSettings = { mainBackStack.navigateTo(NavigationModel(SettingsNavKey)) },
    )
}

@Composable
private fun PlaceholderContent(
    slot: RootTabSlot,
    showSettings: Boolean,
    onOpenSettings: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        ContentContainer(
            header = {
                ScreenHeader(
                    title = stringResource(slot.label),
                    actions = if (showSettings) {
                        {
                            IconButton(onClick = onOpenSettings) {
                                Icon(
                                    painter = painterResource(DesignSystemRes.drawable.ic_config_filled),
                                    contentDescription = stringResource(UiRes.string.settings),
                                )
                            }
                        }
                    } else {
                        null
                    },
                )
            },
        )
        EmptyState(
            title = stringResource(Res.string.root_placeholder_title),
            text = stringResource(Res.string.root_placeholder_text),
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        PlaceholderContent(slot = RootTabSlot.HOME, showSettings = true, onOpenSettings = { })
    }
}
