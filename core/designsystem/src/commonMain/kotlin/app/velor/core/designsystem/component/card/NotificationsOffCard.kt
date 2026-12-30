package app.velor.core.designsystem.component.card

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.notifications_off_text
import app.velor.core.designsystem.resources.notifications_off_title
import app.velor.core.designsystem.resources.notifications_off_turn_on
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.stringResource

@Composable
fun NotificationsOffCard(
    modifier: Modifier = Modifier,
    onTurnOn: () -> Unit,
) {
    Card(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm)) {
            Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs)) {
                Text(text = stringResource(Res.string.notifications_off_title), variant = TextVariant.Subtitle)
                Text(
                    text = stringResource(Res.string.notifications_off_text),
                    variant = TextVariant.BodySmall,
                    color = VelorTheme.colors.muted,
                )
            }
            Button(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(Res.string.notifications_off_turn_on),
                onClick = onTurnOn,
            )
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        NotificationsOffCard(modifier = Modifier.padding(VelorTheme.spacing.md), onTurnOn = { })
    }
}
