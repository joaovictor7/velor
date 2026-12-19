package app.velor.core.designsystem.component.keypad

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.sp
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ic_backspace
import app.velor.core.designsystem.resources.keypad_backspace
import app.velor.core.designsystem.resources.keypad_clear
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val keyHeight = VelorTheme.sizing.controlMd
private val keyGap = VelorTheme.spacing.xs
private val backspaceIconSize = VelorTheme.sizing.iconLg
private val digitRows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"))

@Composable
fun Keypad(
    modifier: Modifier = Modifier,
    extraKey: String = "00",
    extraKeyDescription: String? = null,
    onKey: (String) -> Unit,
    onBackspace: () -> Unit,
    onBackspaceLongClick: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(keyGap),
    ) {
        digitRows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(keyGap)) {
                row.forEach { key ->
                    KeypadKey(modifier = Modifier.weight(1f), onClick = { onKey(key) }) { KeyLabel(key) }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(keyGap)) {
            KeypadKey(
                modifier = Modifier.weight(1f),
                description = extraKeyDescription,
                onClick = { onKey(extraKey) },
            ) {
                KeyLabel(extraKey, hideFromReader = extraKeyDescription != null)
            }
            KeypadKey(modifier = Modifier.weight(1f), onClick = { onKey("0") }) { KeyLabel("0") }
            KeypadKey(
                modifier = Modifier.weight(1f),
                onClick = onBackspace,
                onLongClick = onBackspaceLongClick,
                onLongClickLabel = stringResource(Res.string.keypad_clear),
            ) {
                Icon(
                    modifier = Modifier.size(backspaceIconSize),
                    painter = painterResource(Res.drawable.ic_backspace),
                    contentDescription = stringResource(Res.string.keypad_backspace),
                    tint = VelorTheme.colors.ink,
                )
            }
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun KeypadKey(
    modifier: Modifier,
    description: String? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    content: @Composable () -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    Box(
        modifier = modifier
            .height(keyHeight)
            .background(colors.surface, shape)
            .border(VelorTheme.stroke.hairline, colors.line, shape)
            .clip(shape)
            .combinedClickable(
                role = Role.Button,
                onLongClickLabel = onLongClickLabel,
                onLongClick = onLongClick,
                onClick = onClick,
            )
            .semantics { description?.let { contentDescription = it } },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun KeyLabel(label: String, hideFromReader: Boolean = false) {
    MaterialText(
        modifier = if (hideFromReader) Modifier.clearAndSetSemantics { } else Modifier,
        text = label,
        style = VelorTheme.typography.amount.copy(fontSize = 21.sp, fontWeight = FontWeight.Medium),
        color = VelorTheme.colors.ink,
        maxLines = 1,
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Keypad(modifier = Modifier.padding(VelorTheme.spacing.md), onKey = { }, onBackspace = { })
    }
}
