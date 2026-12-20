package app.velor.core.designsystem.component.badge

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_config_filled
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource

internal fun attentionDescription(visible: Boolean, description: String?): String? =
    description.takeIf { visible }

/**
 * Puts the attention dot (expense color, ringed with the background) on the top end corner of [content], an icon.
 * While [visible] and [description] is set, the spoken name of the content becomes [description].
 */
@Composable
fun AttentionDotBox(
    modifier: Modifier = Modifier,
    visible: Boolean,
    description: String? = null,
    content: @Composable () -> Unit,
) {
    val spoken = attentionDescription(visible, description)
    val named = if (spoken != null) modifier.clearAndSetSemantics { contentDescription = spoken } else modifier
    Box(modifier = named) {
        content()
        if (visible) {
            val colors = VelorTheme.colors
            val ring = VelorTheme.stroke.regular
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = ring, y = -ring)
                    .size(VelorTheme.sizing.dot)
                    .background(colors.expense, CircleShape)
                    .border(ring, colors.bg, CircleShape)
                    .semantics { },
            )
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Row(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            AttentionDotBox(visible = true, description = "Settings. Sync needs attention") {
                Icon(painter = painterResource(Res.drawable.ic_config_filled), contentDescription = "Settings")
            }
            AttentionDotBox(modifier = Modifier.padding(start = VelorTheme.spacing.md), visible = false) {
                Icon(painter = painterResource(Res.drawable.ic_config_filled), contentDescription = "Settings")
            }
        }
    }
}
