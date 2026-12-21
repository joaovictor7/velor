package app.velor.core.designsystem.component.badge

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ledger_entry_unsent
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.stringResource

/** The line of a detail that is not in the account yet; with [actionLabel], a link-like button ends it. */
@Composable
fun UnsentNote(
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = stringResource(Res.string.ledger_entry_unsent),
            variant = TextVariant.BodySmall,
            color = VelorTheme.colors.muted,
        )
        if (actionLabel != null) Button(text = actionLabel, variant = ButtonVariant.Ghost, onClick = onAction)
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Row(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            UnsentNote(actionLabel = "See sync")
        }
    }
}
