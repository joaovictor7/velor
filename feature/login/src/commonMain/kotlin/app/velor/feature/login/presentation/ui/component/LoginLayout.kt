package app.velor.feature.login.presentation.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.component.toast.ToastHost
import app.velor.core.designsystem.component.toast.ToastState
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.feature.login.resources.Res
import app.velor.feature.login.resources.login_caption_last_access
import app.velor.feature.login.resources.login_hero_subtitle
import app.velor.feature.login.resources.login_hero_title
import org.jetbrains.compose.resources.stringResource

private val compactHeroHorizontalPadding = 24.dp
private val compactHeroVerticalPadding = 24.dp
private val compactFormTopPadding = 22.dp
private val compactFormBottomPadding = 30.dp
private val wideHeroHorizontalPadding = 56.dp
private val wideHeroVerticalPadding = 48.dp
private val wideFormPadding = 48.dp
private val wideFormMaxWidth = 380.dp
private val wideSubtitleMaxWidth = 460.dp

@Composable
internal fun LoginLayout(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    caption: String,
    compactTitle: String = title,
    compactSubtitle: String = subtitle,
    showPreview: Boolean = false,
    toastState: ToastState? = null,
    heroAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier = modifier.fillMaxSize().background(VelorTheme.colors.bg)) {
        if (LocalWindowWidthClass.current == WindowWidthClass.Compact) {
            CompactLayout(
                title = compactTitle,
                subtitle = compactSubtitle,
                caption = caption,
                showPreview = showPreview,
                heroAction = heroAction,
                content = content,
            )
        } else {
            WideLayout(
                title = title,
                subtitle = subtitle,
                heroAction = heroAction,
                content = content,
            )
        }
        if (toastState != null) {
            ToastHost(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                    )
                    .padding(VelorTheme.spacing.semiLarge),
                state = toastState,
            )
        }
    }
}

@Composable
private fun CompactLayout(
    title: String,
    subtitle: String,
    caption: String,
    showPreview: Boolean,
    heroAction: (@Composable () -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = VelorTheme.colors
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    color = colors.hero,
                    shape = RoundedCornerShape(
                        bottomStart = VelorTheme.radius.sheet,
                        bottomEnd = VelorTheme.radius.sheet,
                    ),
                )
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = compactHeroHorizontalPadding, vertical = compactHeroVerticalPadding),
            verticalArrangement = Arrangement.spacedBy(if (showPreview) 18.dp else 28.dp),
        ) {
            HeroTopRow(caption = caption, heroAction = heroAction)
            if (showPreview) LedgerPreview(wide = false)
            Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.small)) {
                Text(text = title, variant = TextVariant.Display, color = colors.onHero)
                Text(text = subtitle, variant = TextVariant.BodySmall, color = colors.heroMuted)
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                )
                .verticalScroll(rememberScrollState())
                .padding(
                    start = VelorTheme.spacing.large,
                    end = VelorTheme.spacing.large,
                    top = compactFormTopPadding,
                    bottom = compactFormBottomPadding,
                ),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.medium),
            content = content,
        )
    }
}

@Composable
private fun WideLayout(
    title: String,
    subtitle: String,
    heroAction: (@Composable () -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = VelorTheme.colors
    Row(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(colors.hero)
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Top + WindowInsetsSides.Start + WindowInsetsSides.Bottom
                    )
                )
                .padding(horizontal = wideHeroHorizontalPadding, vertical = wideHeroVerticalPadding),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xxLarge),
        ) {
            HeroTopRow(caption = stringResource(Res.string.login_caption_last_access), heroAction = heroAction)
            Spacer(modifier = Modifier.weight(1f))
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = stringResource(Res.string.login_hero_title),
                    variant = TextVariant.Display,
                    color = colors.onHero,
                )
                Text(
                    modifier = Modifier.widthIn(max = wideSubtitleMaxWidth),
                    text = stringResource(Res.string.login_hero_subtitle),
                    variant = TextVariant.Body,
                    color = colors.heroMuted,
                )
            }
            LedgerPreview(wide = true)
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Top + WindowInsetsSides.End + WindowInsetsSides.Bottom
                    )
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .padding(wideFormPadding)
                    .widthIn(max = wideFormMaxWidth)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(
                    modifier = Modifier.padding(bottom = VelorTheme.spacing.small),
                    verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.small),
                ) {
                    Text(text = title, variant = TextVariant.Display)
                    Text(text = subtitle, variant = TextVariant.Body, color = colors.muted)
                }
                content()
            }
        }
    }
}

@Composable
private fun HeroTopRow(
    caption: String,
    heroAction: (@Composable () -> Unit)?,
) {
    val colors = VelorTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = "Velor", variant = TextVariant.Kicker, color = colors.onHero)
        Row(
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = caption, variant = TextVariant.Kicker, color = colors.heroMuted)
            heroAction?.invoke()
        }
    }
}
