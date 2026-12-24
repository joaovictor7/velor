package app.velor.core.designsystem.component.toast

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.toast.enums.ToastKind
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.bottom_sheet_close
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val toastMinHeight = VelorTheme.sizing.controlLg
private val toastStartPadding = VelorTheme.spacing.md
private val toastEndPadding = VelorTheme.spacing.xs
private val toastElevation = VelorTheme.elevation.raised
private val iconSize = VelorTheme.sizing.iconMd
private val actionHeight = VelorTheme.sizing.controlMd
private val actionHorizontalPadding = VelorTheme.spacing.sm

/** As wide as its [message]; a tap outside the action calls [onDismiss]. */
@Composable
fun Toast(
    modifier: Modifier = Modifier,
    message: String,
    kind: ToastKind = ToastKind.Info,
    onDismiss: () -> Unit = {},
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    Row(
        modifier = modifier
            .shadow(toastElevation, shape)
            .background(colors.ink, shape)
            .clip(shape)
            .clickable(onClickLabel = stringResource(Res.string.bottom_sheet_close), onClick = onDismiss)
            .defaultMinSize(minHeight = toastMinHeight)
            .padding(start = toastStartPadding, end = if (onAction == null) toastStartPadding else toastEndPadding)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        Icon(
            modifier = Modifier.size(iconSize),
            painter = painterResource(kind.icon),
            contentDescription = null,
            tint = colors.inverseAccent,
        )
        MaterialText(
            modifier = Modifier.weight(1f, fill = false).padding(vertical = VelorTheme.spacing.sm),
            text = message,
            style = VelorTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = colors.bg,
        )
        if (actionLabel != null && onAction != null) {
            Box(
                modifier = Modifier
                    .height(actionHeight)
                    .clip(RoundedCornerShape(VelorTheme.radius.medium))
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = actionHorizontalPadding),
                contentAlignment = Alignment.Center,
            ) {
                MaterialText(
                    text = actionLabel,
                    style = VelorTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.inverseAccent,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            Toast(message = "Conta de luz marcada como paga", kind = ToastKind.Success, actionLabel = "Desfazer") { }
            Toast(message = "Confira o e-mail", kind = ToastKind.Error)
        }
    }
}
