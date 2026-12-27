package app.velor.core.designsystem.component.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonVariant
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme

/**
 * Title of a section with optional [badges] and an optional action on the right, over a divider. It is as tall with
 * the action as without it.
 */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    badges: (@Composable () -> Unit)? = null,
    actionLabel: String? = null,
    actionDescription: String? = null,
    onAction: () -> Unit = {},
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = VelorTheme.sizing.controlMd),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FlowRow(
                modifier = Modifier.weight(1f, fill = false),
                horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxs),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    modifier = Modifier
                        .padding(end = VelorTheme.spacing.xxs)
                        .semantics { heading() },
                    text = title,
                    variant = TextVariant.Kicker,
                )
                badges?.invoke()
            }
            if (actionLabel != null) {
                Button(
                    modifier = if (actionDescription != null) {
                        Modifier.semantics { contentDescription = actionDescription }
                    } else {
                        Modifier
                    },
                    text = actionLabel,
                    variant = ButtonVariant.Ghost,
                    onClick = onAction,
                )
            }
        }
        Divider()
    }
}
