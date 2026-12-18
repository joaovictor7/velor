package app.velor.core.designsystem.component.button

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme

private const val DISABLED_ALPHA = 0.4f
private val socialButtonHeight = 52.dp
private val socialGlyphSize = 28.dp

@Composable
fun SocialButton(
    modifier: Modifier = Modifier,
    text: String,
    glyph: String,
    tag: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.extraLarge)
    val contentAlpha = if (enabled) 1f else DISABLED_ALPHA
    Row(
        modifier = modifier
            .height(socialButtonHeight)
            .background(colors.surface, shape)
            .border(VelorTheme.stroke.hairline, colors.line, shape)
            .clip(shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = VelorTheme.spacing.semiLarge),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.medium),
    ) {
        Box(
            modifier = Modifier
                .alpha(contentAlpha)
                .size(socialGlyphSize)
                .background(colors.surface2, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = glyph, variant = TextVariant.AmountSmall, color = colors.ink)
        }
        Text(
            modifier = Modifier.weight(1f).alpha(contentAlpha),
            text = text,
            variant = TextVariant.Subtitle,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (tag != null) {
            Text(
                modifier = Modifier
                    .background(colors.surface2, CircleShape)
                    .padding(horizontal = VelorTheme.spacing.small, vertical = VelorTheme.spacing.micro * 2),
                text = tag,
                variant = TextVariant.MonoSmall,
                color = colors.muted,
                maxLines = 1,
            )
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.semiLarge),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.small),
        ) {
            SocialButton(modifier = Modifier.fillMaxWidth(), text = "Continue with Google", glyph = "G") {}
            SocialButton(
                modifier = Modifier.fillMaxWidth(),
                text = "Continue with Facebook",
                glyph = "f",
                tag = "coming soon",
                enabled = false,
            ) {}
        }
    }
}
