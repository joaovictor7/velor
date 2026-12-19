package app.velor.core.designsystem.component.sigla

import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import app.velor.core.designsystem.component.asyncimage.AsyncImage
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.theme.VelorTheme

private const val LETTERS = 2

@Composable
fun Sigla(
    modifier: Modifier = Modifier,
    text: String,
    size: SiglaSize = SiglaSize.Regular,
    imageUrl: String? = null,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(size.radius)
    var loaded by remember(imageUrl) { mutableStateOf(false) }
    val letters: @Composable () -> Unit = {
        Text(
            text = text.take(LETTERS).uppercase(),
            style = VelorTheme.typography.amount.copy(
                fontSize = size.fontSize,
                fontWeight = FontWeight.SemiBold,
            ),
            color = colors.ink,
            maxLines = 1,
            softWrap = false,
        )
    }
    Box(
        modifier = modifier
            .size(size.size)
            .clip(shape)
            .background(if (imageUrl != null && loaded) Color.White else colors.surface2, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (imageUrl == null) {
            letters()
        } else {
            AsyncImage(
                modifier = Modifier.fillMaxSize().padding(size.imagePadding),
                url = imageUrl,
                onLoaded = { loaded = true },
                fallback = letters,
            )
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Row(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            SiglaSize.entries.forEach {
                Sigla(modifier = Modifier.padding(end = VelorTheme.spacing.xs), text = "nu", size = it)
            }
        }
    }
}
