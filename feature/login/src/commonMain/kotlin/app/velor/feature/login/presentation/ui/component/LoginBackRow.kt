package app.velor.feature.login.presentation.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DsRes
import app.velor.core.designsystem.resources.ic_back
import app.velor.core.designsystem.resources.toolbar_back_button_content_description

@Composable
internal fun LoginBackRow(label: String, onBack: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.small),
    ) {
        IconButton(onClick = onBack) {
            Icon(
                painter = painterResource(DsRes.drawable.ic_back),
                contentDescription = stringResource(DsRes.string.toolbar_back_button_content_description),
            )
        }
        Text(text = label, variant = TextVariant.Kicker)
    }
}
