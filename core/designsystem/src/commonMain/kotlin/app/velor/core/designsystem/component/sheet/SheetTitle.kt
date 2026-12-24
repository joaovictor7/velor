package app.velor.core.designsystem.component.sheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme

private const val TITLE_MAX_LINES = 2

/** Title of a sheet; the one of an item also has its [leading] mark and a [subtitle]. */
@Composable
internal fun SheetTitle(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String?,
    leading: (@Composable () -> Unit)?,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        leading?.invoke()
        Column(modifier = Modifier.weight(1f)) {
            Text(
                modifier = Modifier.semantics { heading() },
                text = title,
                variant = TextVariant.Title,
                maxLines = TITLE_MAX_LINES,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(text = subtitle, variant = TextVariant.Caption, color = VelorTheme.colors.muted)
            }
        }
    }
}
