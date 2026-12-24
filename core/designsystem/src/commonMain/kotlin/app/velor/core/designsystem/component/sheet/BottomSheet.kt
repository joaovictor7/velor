package app.velor.core.designsystem.component.sheet

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.button.enums.ButtonSize
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.component.toast.ToastHost
import app.velor.core.designsystem.component.toast.ToastState
import app.velor.core.designsystem.extension.dismissKeyboardOnOutsideTouch
import app.velor.core.designsystem.extension.rememberKeyboardOpen
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.bottom_sheet_close
import app.velor.core.designsystem.resources.ic_close
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val handleWidth = VelorTheme.sizing.controlSm
private val handleHeight = VelorTheme.spacing.xxs
private val handleTopPadding = VelorTheme.spacing.sm
private val sheetHorizontalPadding = VelorTheme.spacing.lg
private val sheetBottomPadding = VelorTheme.spacing.xl
private val sheetGap = VelorTheme.spacing.md
private val actionsGap = VelorTheme.spacing.sm
private val titleBarHeight = VelorTheme.sizing.controlMd

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BottomSheet(
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit,
    title: String? = null,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    dismissEnabled: Boolean = true,
    toastState: ToastState? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = VelorTheme.colors
    val dismissAllowed by rememberUpdatedState(dismissEnabled)
    val keyboardOpen = rememberKeyboardOpen()
    ModalBottomSheet(
        modifier = modifier,
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            confirmValueChange = { it != SheetValue.Hidden || dismissAllowed },
        ),
        properties = ModalBottomSheetProperties(
            shouldDismissOnBackPress = dismissEnabled,
            shouldDismissOnClickOutside = dismissEnabled,
        ),
        shape = RoundedCornerShape(topStart = VelorTheme.radius.sheet, topEnd = VelorTheme.radius.sheet),
        containerColor = colors.bg,
        contentColor = colors.ink,
        scrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = SCRIM_ALPHA),
        dragHandle = { SheetHandle() },
    ) {
        BottomSheetContent(
            title = title,
            subtitle = subtitle,
            leading = leading,
            onClose = onDismiss,
            keyboardOpen = keyboardOpen,
            actions = actions,
            toastState = toastState,
            content = content,
        )
    }
}

@Composable
internal fun BottomSheetContent(
    title: String?,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    onClose: () -> Unit,
    keyboardOpen: () -> Boolean,
    actions: (@Composable RowScope.() -> Unit)?,
    toastState: ToastState? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .dismissKeyboardOnOutsideTouch(keyboardOpen)
            .padding(start = sheetHorizontalPadding, end = sheetHorizontalPadding, bottom = sheetBottomPadding),
        verticalArrangement = Arrangement.spacedBy(sheetGap),
    ) {
        if (title != null) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = titleBarHeight),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(actionsGap),
            ) {
                SheetTitle(modifier = Modifier.weight(1f), title = title, subtitle = subtitle, leading = leading)
                IconButton(onClick = onClose) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_close),
                        contentDescription = stringResource(Res.string.bottom_sheet_close),
                    )
                }
            }
        }
        Box(modifier = Modifier.weight(1f, fill = false).fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(sheetGap),
                content = content,
            )
            if (toastState != null) {
                Box(modifier = Modifier.matchParentSize(), contentAlignment = Alignment.BottomCenter) {
                    ToastHost(state = toastState)
                }
            }
        }
        if (actions != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(actionsGap),
                content = actions,
            )
        }
    }
}

@Composable
private fun SheetHandle() {
    Box(
        modifier = Modifier
            .padding(top = handleTopPadding, bottom = VelorTheme.spacing.xs)
            .size(width = handleWidth, height = handleHeight)
            .background(VelorTheme.colors.line, RoundedCornerShape(VelorTheme.radius.full))
    )
}

private const val SCRIM_ALPHA = 0.5f

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(modifier = Modifier.background(VelorTheme.colors.bg)) {
            SheetHandle()
            BottomSheetContent(
                title = "Escolher conta",
                onClose = { },
                keyboardOpen = { false },
                actions = {
                    Button(
                        modifier = Modifier.weight(1f),
                        text = "Cancelar",
                        variant = ButtonVariant.Secondary,
                        size = ButtonSize.Large,
                    ) { }
                    Button(modifier = Modifier.weight(1f), text = "Confirmar", size = ButtonSize.Large) { }
                },
            ) {
                Text(text = "Conteúdo do sheet", variant = TextVariant.BodySmall)
            }
        }
    }
}
