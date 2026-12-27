package app.velor.core.designsystem.component.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.model.AccountKind
import org.jetbrains.compose.resources.painterResource

/** Icon of an account kind; pass a null [contentDescription] when the kind is written beside it. */
@Composable
fun AccountTypeIcon(
    modifier: Modifier = Modifier,
    kind: AccountKind,
    contentDescription: String? = kind.label(),
) {
    Icon(
        modifier = modifier.size(VelorTheme.sizing.iconSm),
        painter = painterResource(kind.icon),
        contentDescription = contentDescription,
        tint = VelorTheme.colors.muted,
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Row(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            AccountKind.entries.forEach { AccountTypeIcon(kind = it) }
        }
    }
}
