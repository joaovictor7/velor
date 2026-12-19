package app.velor.core.designsystem.component.header

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.textfield.SearchField
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.window.WindowSizeProvider
import app.velor.core.designsystem.window.contentPadding
import androidx.compose.foundation.text.input.rememberTextFieldState

private val topBarHeight = VelorTheme.sizing.barHeight
private val topBarGap = VelorTheme.spacing.md
private val leadingGap = VelorTheme.spacing.xs
private val titleFontSize = 24.sp

@Composable
fun TopBar(
    modifier: Modifier = Modifier,
    title: String,
    leading: (@Composable RowScope.() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val padding = LocalWindowWidthClass.current.contentPadding
    Box(modifier = modifier.fillMaxWidth().height(topBarHeight)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(topBarHeight).padding(horizontal = padding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(topBarGap),
        ) {
            MaterialText(
                modifier = Modifier.semantics { heading() },
                text = title,
                style = VelorTheme.typography.title.copy(
                    fontSize = titleFontSize,
                    lineHeight = 30.sp,
                    letterSpacing = (-0.03).em,
                ),
                color = VelorTheme.colors.ink,
                maxLines = 1,
            )
            if (leading != null) {
                Row(
                    modifier = Modifier.padding(start = leadingGap),
                    verticalAlignment = Alignment.CenterVertically,
                    content = leading,
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            trailing?.invoke(this)
        }
        Divider(modifier = Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
@PreviewLightDark
@Preview(name = "Desktop", widthDp = 1280, heightDp = 120)
@Preview(name = "Tablet", widthDp = 1024, heightDp = 120)
private fun Preview() {
    VelorTheme {
        WindowSizeProvider {
            TopBar(
                title = "Extrato",
                leading = { MonthSwitcher(label = "DEZ 2026", onPrevious = { }, onNext = { }) },
                trailing = {
                    SearchField(
                        modifier = Modifier.width(340.dp),
                        state = rememberTextFieldState(),
                        placeholderText = "Buscar lançamentos",
                        shortcutHint = "/",
                    )
                },
            )
        }
    }
}
