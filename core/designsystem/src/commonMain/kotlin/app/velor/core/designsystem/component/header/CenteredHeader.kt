package app.velor.core.designsystem.component.header

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private val headerHeight = VelorTheme.sizing.controlMd
private val titleGap = VelorTheme.spacing.sm

@Composable
internal fun CenteredHeader(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String? = null,
    titleVariant: TextVariant,
    shrinkTitle: Boolean = false,
    exitIcon: DrawableResource,
    exitDescription: String,
    onExit: () -> Unit,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = headerHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(titleGap),
    ) {
        IconButton(onClick = onExit) {
            Icon(painter = painterResource(exitIcon), contentDescription = exitDescription)
        }
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                modifier = Modifier.semantics { heading() },
                text = title,
                variant = titleVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = if (shrinkTitle) TextOverflow.Clip else TextOverflow.Ellipsis,
                shrinkToFit = shrinkTitle,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    variant = TextVariant.Caption,
                    color = VelorTheme.colors.muted,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (actions == null) Spacer(modifier = Modifier.width(headerHeight)) else actions()
    }
}
