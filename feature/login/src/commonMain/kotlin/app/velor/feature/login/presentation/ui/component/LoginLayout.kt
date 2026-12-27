package app.velor.feature.login.presentation.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.velor.core.designsystem.component.button.IconButton
import app.velor.core.designsystem.component.progress.StepProgress
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.component.toast.ToastHost
import app.velor.core.designsystem.component.toast.ToastState
import app.velor.core.designsystem.composition.LocalToastState
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.extension.escapeGoesBack
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.window.WindowWidthClass
import app.velor.feature.login.presentation.ui.lastaccess.LastAccessState
import app.velor.feature.login.resources.Res
import app.velor.feature.login.resources.login_step_label
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DsRes
import app.velor.core.designsystem.resources.ic_back
import app.velor.core.designsystem.resources.toolbar_back_button_content_description

private const val STEP_COUNT = 3
private const val INACTIVE_STEP_ALPHA = 0.22f
private val compactHeroPadding = VelorTheme.spacing.lg
private val compactFormTopPadding = VelorTheme.spacing.lg
private val compactFormBottomPadding = VelorTheme.spacing.xl
private val widePadding = VelorTheme.spacing.xxl
private val wideFormMaxWidth = VelorTheme.sizing.maxWidthFormNarrow

@Composable
internal fun LoginLayout(
    modifier: Modifier = Modifier,
    title: String? = null,
    step: Int? = null,
    lastAccess: LastAccessState = LastAccessState.Sample,
    showPreview: Boolean = false,
    onBack: (() -> Unit)? = null,
    toastState: ToastState? = LocalToastState.current,
    heroAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val escape = if (onBack != null) Modifier.escapeGoesBack() else Modifier
    Box(modifier = modifier.fillMaxSize().then(escape).background(VelorTheme.colors.bg)) {
        if (LocalWindowWidthClass.current == WindowWidthClass.Compact) {
            CompactLayout(
                title = title,
                step = step,
                lastAccess = lastAccess,
                showPreview = showPreview,
                onBack = onBack,
                heroAction = heroAction,
                content = content,
            )
        } else {
            WideLayout(
                title = title,
                step = step,
                lastAccess = lastAccess,
                onBack = onBack,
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
                    .padding(VelorTheme.spacing.md),
                state = toastState,
            )
        }
    }
}

@Composable
private fun CompactLayout(
    title: String?,
    step: Int?,
    lastAccess: LastAccessState,
    showPreview: Boolean,
    onBack: (() -> Unit)?,
    heroAction: (@Composable () -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = VelorTheme.colors
    DarkStatusBars()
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
                .padding(compactHeroPadding),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.lg),
        ) {
            HeroTopRow(heroAction = heroAction)
            if (showPreview) LastAccessPreview(lastAccess = lastAccess, wide = false)
            if (step != null) {
                StepProgress(
                    steps = STEP_COUNT,
                    current = step,
                    showLabel = false,
                    activeColor = colors.onHero,
                    inactiveColor = colors.onHero.copy(alpha = INACTIVE_STEP_ALPHA),
                    gap = VelorTheme.spacing.xs,
                    contentDescription = stringResource(Res.string.login_step_label, step),
                )
            }
            if (title != null) Text(text = title, variant = TextVariant.Headline, color = colors.onHero)
        }
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(
                        start = VelorTheme.spacing.lg,
                        end = VelorTheme.spacing.lg,
                        top = compactFormTopPadding,
                        bottom = compactFormBottomPadding,
                    ),
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
            ) {
                if (onBack != null) BackButton(onBack = onBack)
                content()
            }
        }
    }
}

@Composable
private fun WideLayout(
    title: String?,
    step: Int?,
    lastAccess: LastAccessState,
    onBack: (() -> Unit)?,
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
                .padding(widePadding),
        ) {
            HeroTopRow(heroAction = heroAction)
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                LastAccessPreview(lastAccess = lastAccess, wide = true)
            }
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
                    .padding(widePadding)
                    .widthIn(max = wideFormMaxWidth)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md),
            ) {
                if (onBack != null) BackButton(onBack = onBack)
                if (step != null) {
                    StepProgress(
                        steps = STEP_COUNT,
                        current = step,
                        showLabel = false,
                        gap = VelorTheme.spacing.xs,
                        contentDescription = stringResource(Res.string.login_step_label, step),
                    )
                }
                if (title != null) Text(text = title, variant = TextVariant.Headline)
                content()
            }
        }
    }
}

@Composable
private fun HeroTopRow(heroAction: (@Composable () -> Unit)?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = "Velor", variant = TextVariant.Brand, color = VelorTheme.colors.onHero)
        heroAction?.invoke()
    }
}

@Composable
private fun BackButton(onBack: () -> Unit) {
    IconButton(onClick = onBack) {
        Icon(
            painter = painterResource(DsRes.drawable.ic_back),
            contentDescription = stringResource(DsRes.string.toolbar_back_button_content_description),
        )
    }
}
