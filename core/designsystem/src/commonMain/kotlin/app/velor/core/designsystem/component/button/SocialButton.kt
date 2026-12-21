package app.velor.core.designsystem.component.button

import androidx.compose.foundation.Image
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_google
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource

private const val DISABLED_ALPHA = 0.4f
private val socialButtonHeight = VelorTheme.sizing.controlLg
private val compactSocialButtonHeight = VelorTheme.sizing.controlMd
private val socialLogoSize = VelorTheme.sizing.iconMd
private val loadingIndicatorSize = VelorTheme.sizing.iconSm

/** [logo] is drawn in its own colors: providers do not allow a tinted or single-color version of their mark. */
@Composable
fun SocialButton(
    modifier: Modifier = Modifier,
    text: String,
    logo: Painter,
    tag: String? = null,
    enabled: Boolean = true,
    compact: Boolean = false,
    loading: Boolean = false,
    contentDescription: String? = null,
    onClick: () -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    val contentAlpha = if (enabled) 1f else DISABLED_ALPHA
    if (compact) {
        CompactSocialButton(
            modifier = modifier,
            text = text,
            logo = logo,
            enabled = enabled,
            loading = loading,
            contentDescription = contentDescription,
            onClick = onClick,
        )
        return
    }
    Row(
        modifier = modifier
            .height(socialButtonHeight)
            .background(colors.surface, shape)
            .border(VelorTheme.stroke.hairline, colors.line, shape)
            .clip(shape)
            .clickable(enabled = enabled && !loading, role = Role.Button, onClick = onClick)
            .padding(horizontal = VelorTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        Box(
            modifier = Modifier
                .alpha(contentAlpha)
                .size(socialLogoSize),
            contentAlignment = Alignment.Center,
        ) {
            if (loading) {
                SocialLoadingIndicator()
            } else {
                SocialLogo(logo)
            }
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
                    .padding(horizontal = VelorTheme.spacing.xs, vertical = VelorTheme.spacing.xxs),
                text = tag,
                variant = TextVariant.MonoSmall,
                color = colors.muted,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CompactSocialButton(
    modifier: Modifier,
    text: String,
    logo: Painter,
    enabled: Boolean,
    loading: Boolean,
    contentDescription: String?,
    onClick: () -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    Row(
        modifier = modifier
            .height(compactSocialButtonHeight)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .background(colors.surface, shape)
            .border(VelorTheme.stroke.hairline, colors.line, shape)
            .clip(shape)
            .clickable(enabled = enabled && !loading, role = Role.Button, onClick = onClick)
            .then(
                if (contentDescription == null) {
                    Modifier
                } else {
                    Modifier.semantics { this.contentDescription = contentDescription }
                }
            )
            .padding(horizontal = VelorTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs, Alignment.CenterHorizontally),
    ) {
        if (loading) {
            SocialLoadingIndicator()
        } else {
            SocialLogo(logo)
        }
        Text(
            text = text,
            variant = TextVariant.Label,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SocialLogo(logo: Painter) {
    Image(modifier = Modifier.size(socialLogoSize), painter = logo, contentDescription = null)
}

@Composable
private fun SocialLoadingIndicator() {
    CircularProgressIndicator(
        modifier = Modifier.size(loadingIndicatorSize),
        color = VelorTheme.colors.accent,
        strokeWidth = VelorTheme.stroke.regular,
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        val logo = painterResource(Res.drawable.ic_google)
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            SocialButton(modifier = Modifier.fillMaxWidth(), text = "Continue with Google", logo = logo) {}
            SocialButton(
                modifier = Modifier.fillMaxWidth(),
                text = "Continue with Google",
                logo = logo,
                loading = true,
            ) {}
            Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm)) {
                SocialButton(modifier = Modifier.weight(1f), text = "Google", logo = logo, compact = true) {}
                SocialButton(
                    modifier = Modifier.weight(1f),
                    text = "Google",
                    logo = logo,
                    enabled = false,
                    compact = true,
                ) {}
            }
        }
    }
}
