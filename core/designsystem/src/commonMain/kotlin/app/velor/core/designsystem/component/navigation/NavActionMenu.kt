package app.velor.core.designsystem.component.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import app.velor.core.designsystem.component.flow.color
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.component.flow.icon
import app.velor.core.designsystem.component.flow.label
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalReduceMotion
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.bottom_sheet_close
import app.velor.core.designsystem.resources.nav_action_collapsed
import app.velor.core.designsystem.resources.nav_action_expanded
import app.velor.core.designsystem.resources.nav_action_transfer
import org.jetbrains.compose.resources.stringResource

private const val ENTER_MILLIS = 160
private const val HOLD_MILLIS = 300L
private val slideToOpen = VelorTheme.spacing.sm
private val menuGap = VelorTheme.spacing.lg
private val screenMargin = VelorTheme.spacing.sm
private val menuPadding = VelorTheme.spacing.xxs
private val listMinWidth = VelorTheme.sizing.tileWidth * 2
private val optionMinHeight = VelorTheme.sizing.controlSm
private val optionHorizontalPadding = VelorTheme.spacing.sm
private val optionGap = VelorTheme.spacing.xs
private val optionIconSize = VelorTheme.sizing.iconMd

internal enum class NavActionMenuPlacement { Above, Beside }

/** The options of a [NavAction] over the screen, [NavActionMenuPlacement.Above] or beside the layout that holds it. */
@Composable
internal fun NavActionMenu(
    state: NavActionMenuState,
    label: String,
    options: List<NavActionOption>,
    placement: NavActionMenuPlacement,
) {
    if (!state.visible) return
    val gap = with(LocalDensity.current) { menuGap.roundToPx() }
    val position = remember(state, placement, gap) { NavActionMenuPosition(state, placement, gap) }
    val visibleState = remember { MutableTransitionState(false).apply { targetState = true } }
    Popup(
        popupPositionProvider = position,
        onDismissRequest = state::dismiss,
        properties = PopupProperties(focusable = !state.held, dismissOnClickOutside = !state.held),
    ) {
        AnimatedVisibility(
            visibleState = visibleState,
            enter = if (LocalReduceMotion.current) EnterTransition.None else fadeIn(tween(ENTER_MILLIS)),
        ) {
            NavActionMenuContent(
                modifier = Modifier
                    .onGloballyPositioned { state.menuCoordinates = it }
                    .semantics { paneTitle = label },
                options = options,
                placement = placement,
                highlighted = state.highlighted,
                optionModifier = { index -> Modifier.onGloballyPositioned { state.placeOption(index, it) } },
                onSelect = { option ->
                    state.dismiss()
                    option.onClick()
                },
            )
        }
    }
}

@Composable
internal fun Modifier.menuButtonSemantics(state: NavActionMenuState, options: List<NavActionOption>): Modifier {
    if (options.isEmpty()) return this
    val close = stringResource(Res.string.bottom_sheet_close)
    val expansion = stringResource(
        if (state.visible) Res.string.nav_action_expanded else Res.string.nav_action_collapsed,
    )
    return semantics {
        if (state.visible) contentDescription = close
        stateDescription = expansion
    }
}

/**
 * Holding the button, or sliding up from it, opens the menu under the same finger: it slides to an option and chooses
 * it when released. A tap is left to the button.
 */
@Composable
internal fun Modifier.holdToChoose(state: NavActionMenuState, options: List<NavActionOption>): Modifier {
    val haptics = LocalHapticFeedback.current
    val currentOptions by rememberUpdatedState(options)
    return pointerInput(state) {
        val slideDistance = slideToOpen.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val released = withTimeoutOrNull(HOLD_MILLIS) { releasedBeforeSliding(down, slideDistance) } ?: false
            if (released) return@awaitEachGesture
            haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
            state.hold()
            var finished = false
            try {
                while (!finished) {
                    val change = awaitChange(down)
                    change?.consume()
                    when {
                        change == null -> finished = true
                        change.pressed -> state.slideTo(change.position)
                        else -> {
                            finished = true
                            state.release()?.let { currentOptions.getOrNull(it) }?.onClick?.invoke()
                        }
                    }
                }
            } finally {
                if (state.held) state.dismiss()
            }
        }
    }
}

private suspend fun AwaitPointerEventScope.awaitChange(down: PointerInputChange): PointerInputChange? =
    awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }

private suspend fun AwaitPointerEventScope.releasedBeforeSliding(down: PointerInputChange, distance: Float): Boolean {
    while (true) {
        val change = awaitChange(down)
        if (change == null || !change.pressed) return true
        if (down.position.y - change.position.y > distance) return false
    }
}

private class NavActionMenuPosition(
    private val state: NavActionMenuState,
    private val placement: NavActionMenuPlacement,
    private val gap: Int,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val wanted = when (placement) {
            NavActionMenuPlacement.Above -> IntOffset(
                x = anchorBounds.center.x - popupContentSize.width / 2,
                y = anchorBounds.top - gap - popupContentSize.height,
            )
            NavActionMenuPlacement.Beside -> IntOffset(x = anchorBounds.right + gap, y = anchorBounds.top)
        }
        val position = IntOffset(
            x = wanted.x.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)),
            y = wanted.y.coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0)),
        )
        state.offsetFromButton = position - anchorBounds.topLeft
        return position
    }
}

@Composable
private fun NavActionMenuContent(
    modifier: Modifier = Modifier,
    options: List<NavActionOption>,
    placement: NavActionMenuPlacement,
    highlighted: Int? = null,
    optionModifier: (index: Int) -> Modifier = { Modifier },
    onSelect: (NavActionOption) -> Unit,
) {
    when (placement) {
        NavActionMenuPlacement.Above -> {
            val shape = RoundedCornerShape(VelorTheme.radius.full)
            Row(
                modifier = modifier
                    .padding(horizontal = screenMargin)
                    .menuSurface(shape)
                    .horizontalScroll(rememberScrollState())
                    .padding(menuPadding),
            ) {
                options.forEachIndexed { index, option ->
                    NavActionMenuOption(
                        modifier = optionModifier(index),
                        option = option,
                        shape = shape,
                        highlighted = index == highlighted,
                    ) { onSelect(option) }
                }
            }
        }
        NavActionMenuPlacement.Beside -> Column(
            modifier = modifier
                .menuSurface(RoundedCornerShape(VelorTheme.radius.large))
                .padding(menuPadding)
                .widthIn(min = listMinWidth)
                .width(IntrinsicSize.Max),
        ) {
            options.forEachIndexed { index, option ->
                NavActionMenuOption(
                    modifier = optionModifier(index).fillMaxWidth(),
                    option = option,
                    shape = RoundedCornerShape(VelorTheme.radius.medium),
                    highlighted = index == highlighted,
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
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (highlighted) VelorTheme.colors.surface2 else Color.Transparent)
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
private fun Preview() {
    val options = listOf(FlowType.Expense, FlowType.Income, FlowType.Transfer).map { NavActionOption(flow = it) { } }
    VelorTheme {
        Column(
            modifier = Modifier.background(VelorTheme.colors.bg).padding(VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
        ) {
            NavActionMenuContent(
                options = options,
                placement = NavActionMenuPlacement.Above,
                highlighted = 1,
                onSelect = { },
            )
            NavActionMenuContent(options = options, placement = NavActionMenuPlacement.Beside, onSelect = { })
        }
    }
}
