package app.velor.core.designsystem.component.header

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_back
import app.velor.core.designsystem.resources.ic_search
import app.velor.core.designsystem.resources.toolbar_back_button_content_description
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val headerHeight = VelorTheme.sizing.controlMd
private val topPadding = VelorTheme.spacing.sm
private val titleGap = VelorTheme.spacing.sm
private val actionsGap = VelorTheme.spacing.xs

@Composable
fun ScreenHeader(
    modifier: Modifier = Modifier,
    title: String,
    compact: Boolean = false,
    onBack: (() -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = topPadding)
            .height(headerHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(titleGap),
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(Res.drawable.ic_back),
                    contentDescription = stringResource(Res.string.toolbar_back_button_content_description),
                )
            }
        }
        Text(
            modifier = Modifier.weight(1f).semantics { heading() },
            text = title,
            variant = if (compact) TextVariant.Title else TextVariant.Display,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (actions != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(actionsGap),
                content = actions,
            )
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            ScreenHeader(title = "Análises") {
                IconButton(onClick = { }) {
                    Icon(painter = painterResource(Res.drawable.ic_search), contentDescription = null)
                }
            }
            ScreenHeader(title = "Conta", compact = true, onBack = { })
        }
    }
}
