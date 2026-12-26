package app.velor.core.designsystem.component.sheet

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.button.enums.ButtonSize
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.kbd.Kbd
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.component.toast.ToastHost
import app.velor.core.designsystem.composition.LocalToastState
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.extension.dismissKeyboardOnOutsideTouch
import app.velor.core.designsystem.extension.rememberKeyboardOpen
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.bottom_sheet_close
import app.velor.core.designsystem.resources.ic_close
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.window.WindowSizeProvider
import app.velor.core.designsystem.window.WindowWidthClass
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val ESC_LABEL = "ESC"
private const val SCRIM_ALPHA = 0.38f
private const val SCRIM_DURATION_MS = 180
private const val SHEET_DURATION_MS = 240
private val expandedWidth = VelorTheme.sizing.maxWidthContent
private val mediumWidth = VelorTheme.sizing.maxWidthContent
private val slideDistance = VelorTheme.spacing.lg
private val headerHeight = VelorTheme.sizing.barHeight
private val horizontalPadding = VelorTheme.spacing.xl
private val contentVerticalPadding = VelorTheme.spacing.lg
private val contentGap = VelorTheme.spacing.md
private val headerGap = VelorTheme.spacing.sm
private val actionsTopPadding = VelorTheme.spacing.md
private val actionsBottomPadding = VelorTheme.spacing.lg
private val actionsGap = VelorTheme.spacing.sm
private val slideEasing = CubicBezierEasing(0.2f, 0.7f, 0.2f, 1f)

/**
 * Modal sheet anchored to the end of the window, for forms and detail flows on Medium and Expanded windows.
 * It closes on Esc, on the scrim and on the close button by calling [onDismiss] unless [dismissEnabled] is false;
 * [actions] fill the footer. [scrollable] works as in [AdaptiveSheet].
 */
@Composable
fun SideSheet(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    onDismiss: () -> Unit,
    actions: (@Composable RowScope.() -> Unit)? = null,
    dismissEnabled: Boolean = true,
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dismiss = { if (dismissEnabled) onDismiss() }
    val width = if (LocalWindowWidthClass.current == WindowWidthClass.Expanded) expandedWidth else mediumWidth
    val slideOffset = with(LocalDensity.current) { slideDistance.roundToPx() }
    val visibleState = remember { MutableTransitionState(false).apply { targetState = true } }
    val focusRequester = remember { FocusRequester() }
    val keyboardOpen = rememberKeyboardOpen()
    Popup(
        onDismissRequest = dismiss,
        properties = PopupProperties(focusable = true, dismissOnClickOutside = false),
    ) {
        val focusManager = LocalFocusManager.current
        LaunchedEffect(Unit) { focusRequester.requestFocus() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(focusRequester)
                .focusable()
                .onPreviewKeyEvent { event ->
                    val escape = event.type == KeyEventType.KeyDown && event.key == Key.Escape
                    if (escape) dismiss()
                    escape
                },
        ) {
            AnimatedVisibility(
                visibleState = visibleState,
                enter = fadeIn(tween(SCRIM_DURATION_MS)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = SCRIM_ALPHA))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { if (keyboardOpen()) focusManager.clearFocus() else dismiss() },
                        ),
                )
            }
            AnimatedVisibility(
                modifier = Modifier.align(Alignment.CenterEnd),
                visibleState = visibleState,
                enter = fadeIn(tween(SHEET_DURATION_MS)) +
                    slideInHorizontally(tween(SHEET_DURATION_MS, easing = slideEasing)) { slideOffset },
            ) {
                SideSheetContent(
                    modifier = modifier.width(width).fillMaxHeight(),
                    title = title,
                    subtitle = subtitle,
                    leading = leading,
                    onClose = dismiss,
                    keyboardOpen = keyboardOpen,
                    actions = actions,
                    scrollable = scrollable,
                    content = content,
                )
            }
        }
    }
}

@Composable
internal fun SideSheetContent(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    onClose: () -> Unit,
    keyboardOpen: () -> Boolean,
    actions: (@Composable RowScope.() -> Unit)?,
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = VelorTheme.colors
    Row(
        modifier = modifier
            .background(colors.bg)
            .dismissKeyboardOnOutsideTouch(keyboardOpen),
    ) {
        Box(modifier = Modifier.width(VelorTheme.stroke.hairline).fillMaxHeight().background(colors.line))
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = headerHeight).padding(horizontal = horizontalPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(headerGap),
            ) {
                SheetTitle(modifier = Modifier.weight(1f), title = title, subtitle = subtitle, leading = leading)
                Kbd(text = ESC_LABEL)
                IconButton(onClick = onClose) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_close),
                        contentDescription = stringResource(Res.string.bottom_sheet_close),
                    )
                }
            }
            Divider()
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                        .padding(horizontal = horizontalPadding, vertical = contentVerticalPadding),
                    verticalArrangement = Arrangement.spacedBy(contentGap),
                    content = content,
                )
                LocalToastState.current?.let {
                    ToastHost(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = horizontalPadding, vertical = contentVerticalPadding),
                        state = it,
                    )
                }
            }
            if (actions != null) {
                Divider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = horizontalPadding,
                            end = horizontalPadding,
                            top = actionsTopPadding,
                            bottom = actionsBottomPadding,
                        ),
                    horizontalArrangement = Arrangement.spacedBy(actionsGap),
                    content = actions,
                )
            }
        }
    }
}

@Composable
@PreviewLightDark
@Preview(name = "Tablet", widthDp = 1024, heightDp = 768)
private fun Preview() {
    VelorTheme {
        WindowSizeProvider {
            Box(modifier = Modifier.fillMaxSize().background(VelorTheme.colors.surface2)) {
                SideSheetContent(
                    modifier = Modifier.width(mediumWidth).fillMaxHeight().align(Alignment.CenterEnd),
                    title = "Novo lançamento",
                    onClose = { },
                    keyboardOpen = { false },
                    actions = {
                        Button(
                            modifier = Modifier.weight(1f),
                            text = "Cancelar",
                            variant = ButtonVariant.Secondary,
                            size = ButtonSize.Large,
                        ) { }
                        Button(modifier = Modifier.weight(1f), text = "Salvar", size = ButtonSize.Large) { }
                    },
                ) {
                    Text(text = "Conteúdo da gaveta", variant = TextVariant.BodySmall)
                }
            }
        }
    }
}
