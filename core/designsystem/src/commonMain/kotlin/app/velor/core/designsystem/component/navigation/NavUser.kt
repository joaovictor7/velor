package app.velor.core.designsystem.component.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.sp
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.theme.VelorTheme

private val avatarSize = VelorTheme.sizing.controlXs
private val userTopPadding = VelorTheme.spacing.sm
private val userHorizontalPadding = VelorTheme.spacing.xs
private val userMargin = VelorTheme.spacing.xs
private val userGap = VelorTheme.spacing.sm

@Composable
fun NavUser(
    modifier: Modifier = Modifier,
    initials: String,
    label: String? = null,
) {
    val colors = VelorTheme.colors
    Column(modifier = modifier.fillMaxWidth().padding(top = userMargin)) {
        Divider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = userHorizontalPadding, end = userHorizontalPadding, top = userTopPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (label == null) Arrangement.Center else Arrangement.spacedBy(userGap),
        ) {
            Box(
                modifier = Modifier.size(avatarSize).background(colors.surface2, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                MaterialText(
                    text = initials,
                    style = VelorTheme.typography.monoCaption.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                    color = colors.ink,
                    maxLines = 1,
                )
            }
            if (label != null) {
                MaterialText(
                    modifier = Modifier.weight(1f),
                    text = label,
                    style = VelorTheme.typography.caption.copy(fontSize = 13.sp),
                    color = colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            NavUser(initials = "NM", label = "nome@email.com")
            NavUser(initials = "NM")
        }
    }
}
