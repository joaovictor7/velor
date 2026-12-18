package app.velor.core.designsystem.component.toast

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.toast.enums.ToastKind
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource

private val toastMinHeight = 52.dp
private val toastStartPadding = 16.dp
private val toastEndPadding = 8.dp
private val toastElevation = 10.dp
private val iconSize = 20.dp
private val actionHeight = 44.dp
private val actionHorizontalPadding = 12.dp

@Composable
fun Toast(
    modifier: Modifier = Modifier,
    message: String,
    kind: ToastKind = ToastKind.Info,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.extraLarge)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(toastElevation, shape)
            .background(colors.ink, shape)
            .defaultMinSize(minHeight = toastMinHeight)
            .padding(start = toastStartPadding, end = toastEndPadding)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.medium),
    ) {
        Icon(
            modifier = Modifier.size(iconSize),
            painter = painterResource(kind.icon),
            contentDescription = null,
            tint = colors.inverseAccent,
        )
        MaterialText(
            modifier = Modifier.weight(1f).padding(vertical = VelorTheme.spacing.medium),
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
            modifier = Modifier.padding(VelorTheme.spacing.semiLarge),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.small),
        ) {
            Toast(message = "Conta de luz marcada como paga", kind = ToastKind.Success, actionLabel = "Desfazer") { }
            Toast(message = "Confira o e-mail", kind = ToastKind.Error)
        }
    }
}
