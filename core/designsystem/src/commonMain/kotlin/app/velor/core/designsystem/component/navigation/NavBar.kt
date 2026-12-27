package app.velor.core.designsystem.component.navigation

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.sp
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.component.text.shrinkAutoSize
import app.velor.core.designsystem.composition.LocalReduceMotion
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_add
import app.velor.core.designsystem.resources.ic_nav_accounts
import app.velor.core.designsystem.resources.ic_nav_analytics
import app.velor.core.designsystem.resources.ic_nav_home
import app.velor.core.designsystem.resources.ic_nav_ledger
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private val itemHeight = VelorTheme.sizing.controlLg
private val barTopPadding = VelorTheme.spacing.xs
private val pillWidth = VelorTheme.sizing.controlLg + VelorTheme.spacing.xs
private val pillHeight = VelorTheme.sizing.controlXs
private val itemIconSize = VelorTheme.sizing.iconLg
private val itemGap = VelorTheme.spacing.xxs
private val labelFontSize = 11.sp
private val labelAutoSize = shrinkAutoSize(labelFontSize)
private val centerWidth = VelorTheme.sizing.controlLg
private val centerHeight = VelorTheme.sizing.controlMd
private val centerIconSize = VelorTheme.sizing.iconLg

private const val PILL_ALPHA = 0.16f
private const val PILL_MILLIS = 200
private const val PRESSED_ICON_SCALE = 0.92f
private const val OPEN_ICON_ROTATION = 45f
private const val MENU_ICON_MILLIS = 160

@Immutable
class NavBarItem(
    val icon: DrawableResource,
    val label: String,
    val selected: Boolean,
    val shortcut: String? = null,
    val onClick: () -> Unit,
)

@Composable
fun NavBar(
    modifier: Modifier = Modifier,
    items: List<NavBarItem>,
    centerIndex: Int = items.size / 2,
    center: (@Composable () -> Unit)? = null,
) {
    val colors = VelorTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Divider()
        Row(modifier = Modifier.fillMaxWidth().padding(top = barTopPadding)) {
            items.forEachIndexed { index, item ->
                if (center != null && index == centerIndex) {
                    Box(modifier = Modifier.weight(1f).height(itemHeight), contentAlignment = Alignment.Center) {
                        center()
                    }
                }
                NavBarTab(modifier = Modifier.weight(1f), item = item)
            }
            if (center != null && centerIndex >= items.size) {
                Box(modifier = Modifier.weight(1f).height(itemHeight), contentAlignment = Alignment.Center) {
                    center()
                }
            }
        }
    }
}

/** A tap opens the menu of [options]. */
@Composable
fun NavBarCenterButton(
    modifier: Modifier = Modifier,
    contentDescription: String,
    options: List<NavActionOption>,
) {
    val colors = VelorTheme.colors
    var menuOpen by remember { mutableStateOf(false) }
    val iconRotation by animateFloatAsState(
        targetValue = if (menuOpen) OPEN_ICON_ROTATION else 0f,
        animationSpec = if (LocalReduceMotion.current) snap() else tween(MENU_ICON_MILLIS),
    )
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    Box(
        modifier = modifier
            .size(width = centerWidth, height = centerHeight)
            .background(colors.primary, shape)
            .clip(shape)
            .clickable(role = Role.Button) { menuOpen = !menuOpen },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            modifier = Modifier.size(centerIconSize).graphicsLayer { rotationZ = iconRotation },
            painter = painterResource(Res.drawable.ic_add),
            contentDescription = contentDescription,
            tint = colors.onPrimary,
        )
        if (menuOpen) {
            NavActionMenu(
                label = contentDescription,
                options = options,
                placement = NavActionMenuPlacement.Above,
                onDismiss = { menuOpen = false },
            )
        }
    }
}

@Composable
private fun NavBarTab(modifier: Modifier, item: NavBarItem) {
    val colors = VelorTheme.colors
    val reduceMotion = LocalReduceMotion.current
    val contentColor = if (item.selected) colors.ink else colors.muted
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val iconScale by animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) PRESSED_ICON_SCALE else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
    )
    val pillProgress by animateFloatAsState(
        targetValue = if (item.selected) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(PILL_MILLIS),
    )
    val pillShape = RoundedCornerShape(VelorTheme.radius.full)
    val pillScale = if (item.selected && !reduceMotion) pillProgress else 1f
    Column(
        modifier = modifier
            .height(itemHeight)
            .selectable(
                selected = item.selected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = item.onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(itemGap, Alignment.CenterVertically),
    ) {
        Box(
            modifier = Modifier
                .size(width = pillWidth, height = pillHeight)
                .clip(pillShape)
                .indication(interactionSource, LocalIndication.current),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = pillScale
                        alpha = pillProgress
                    }
                    .background(colors.primary.copy(alpha = PILL_ALPHA), pillShape),
            )
            Icon(
                modifier = Modifier
                    .size(itemIconSize)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    },
                painter = painterResource(item.icon),
                contentDescription = null,
                tint = contentColor,
            )
        }
        MaterialText(
            modifier = Modifier.padding(horizontal = VelorTheme.spacing.xxs),
            text = item.label,
            style = VelorTheme.typography.label.copy(fontSize = labelFontSize),
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            autoSize = labelAutoSize,
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        NavBar(
            items = listOf(
                NavBarItem(Res.drawable.ic_nav_home, "Início", selected = true) { },
                NavBarItem(Res.drawable.ic_nav_ledger, "Extrato", selected = false) { },
                NavBarItem(Res.drawable.ic_nav_analytics, "Análises", selected = false) { },
                NavBarItem(Res.drawable.ic_nav_accounts, "Contas", selected = false) { },
            ),
            center = {
                NavBarCenterButton(
                    contentDescription = "Lançar",
                    options = listOf(NavActionOption(flow = FlowType.Expense) { }),
                )
            },
        )
    }
}
