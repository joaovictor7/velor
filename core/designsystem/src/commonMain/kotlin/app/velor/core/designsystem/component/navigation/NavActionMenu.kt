package app.velor.core.designsystem.component.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import app.velor.core.designsystem.component.flow.color
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.component.flow.icon
import app.velor.core.designsystem.component.flow.label
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalReduceMotion
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.nav_action_transfer
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val ENTER_MILLIS = 160
private val menuGap = VelorTheme.spacing.lg
private val screenMargin = VelorTheme.spacing.xs
private val menuPadding = VelorTheme.spacing.xxs
private val listMinWidth = VelorTheme.sizing.tileWidth * 2
private val optionMinHeight = VelorTheme.sizing.controlSm
private val optionHorizontalPadding = VelorTheme.spacing.sm
private val optionGap = VelorTheme.spacing.xs
private val optionIconSize = VelorTheme.sizing.iconMd

internal enum class NavActionMenuPlacement { Above, Beside }

/** The options of a [NavAction] over the screen, [NavActionMenuPlacement.Above] or beside the layout that holds it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NavActionMenu(
    label: String,
    options: List<NavActionOption>,
    placement: NavActionMenuPlacement,
    onDismiss: () -> Unit,
) {
    val position = TooltipDefaults.rememberTooltipPositionProvider(
        positioning = when (placement) {
            NavActionMenuPlacement.Above -> TooltipAnchorPosition.Above
            NavActionMenuPlacement.Beside -> TooltipAnchorPosition.End
        },
        spacingBetweenTooltipAndAnchor = menuGap,
    )
    val visibleState = remember { MutableTransitionState(false).apply { targetState = true } }
    Popup(
        popupPositionProvider = position,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        AnimatedVisibility(
            visibleState = visibleState,
            enter = if (LocalReduceMotion.current) EnterTransition.None else fadeIn(tween(ENTER_MILLIS)),
        ) {
            NavActionMenuContent(
                modifier = Modifier.semantics { paneTitle = label },
                options = options,
                placement = placement,
                onSelect = { option ->
                    onDismiss()
                    option.onClick()
                },
            )
        }
    }
}

@Composable
private fun NavActionMenuContent(
    modifier: Modifier = Modifier,
    options: List<NavActionOption>,
    placement: NavActionMenuPlacement,
    onSelect: (NavActionOption) -> Unit,
) {
    when (placement) {
        NavActionMenuPlacement.Above -> FlowRow(
            modifier = modifier
                .padding(horizontal = screenMargin)
                .menuSurface(RoundedCornerShape(VelorTheme.radius.large))
                .padding(menuPadding),
            horizontalArrangement = Arrangement.Center,
        ) {
            options.forEach { option ->
                NavActionMenuOption(
                    modifier = Modifier,
                    option = option,
                    shape = RoundedCornerShape(VelorTheme.radius.full),
                ) { onSelect(option) }
            }
        }
        NavActionMenuPlacement.Beside -> Column(
            modifier = modifier
                .menuSurface(RoundedCornerShape(VelorTheme.radius.large))
                .padding(menuPadding)
                .widthIn(min = listMinWidth)
                .width(IntrinsicSize.Max),
        ) {
            options.forEach { option ->
                NavActionMenuOption(
                    modifier = Modifier.fillMaxWidth(),
                    option = option,
                    shape = RoundedCornerShape(VelorTheme.radius.medium),
                ) { onSelect(option) }
            }
        }
    }
}

@Composable
private fun NavActionMenuOption(
    modifier: Modifier,
    option: NavActionOption,
    shape: Shape,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = optionMinHeight)
            .padding(horizontal = optionHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(optionGap),
    ) {
        Icon(
            modifier = Modifier.size(optionIconSize),
            painter = painterResource(option.flow.icon),
            contentDescription = null,
            tint = option.flow.color(),
        )
        Text(text = option.label(), variant = TextVariant.BodyMedium, maxLines = 1)
    }
}

/** The menu names the action, so a transfer reads "Transferir" and not the name of the type. */
@Composable
private fun NavActionOption.label(): String =
    if (flow == FlowType.Transfer) stringResource(Res.string.nav_action_transfer) else flow.label()

@Composable
private fun Modifier.menuSurface(shape: Shape): Modifier = this
    .shadow(VelorTheme.elevation.raised, shape)
    .background(VelorTheme.colors.surface, shape)
    .border(VelorTheme.stroke.hairline, VelorTheme.colors.line, shape)

@Composable
@PreviewLightDark
@Preview(name = "Large text", fontScale = 1.5f, widthDp = 360)
private fun MenuPreview() {
    val options = listOf(FlowType.Expense, FlowType.Income, FlowType.Transfer).map { NavActionOption(flow = it) { } }
    VelorTheme {
        Column(
            modifier = Modifier.background(VelorTheme.colors.bg).padding(VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
        ) {
            NavActionMenuContent(
                options = options,
                placement = NavActionMenuPlacement.Above,
                onSelect = { },
            )
            NavActionMenuContent(options = options, placement = NavActionMenuPlacement.Beside, onSelect = { })
        }
    }
}
