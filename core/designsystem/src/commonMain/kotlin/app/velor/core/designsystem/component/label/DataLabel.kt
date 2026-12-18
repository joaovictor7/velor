package app.velor.core.designsystem.component.label

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.dimension.Spacing
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.toolbar_back_button_content_description
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun DataLabel(
    labelTitleId: StringResource,
    labelText: String
) {
    DataLabel(labelTitleId = labelTitleId, labelText = AnnotatedString(labelText))
}

@Composable
fun DataLabel(
    labelTitleId: StringResource,
    labelText: AnnotatedString
) {
    Column {
        Column(
            modifier = Modifier.padding(horizontal = Spacing.small, vertical = Spacing.medium),
            verticalArrangement = Arrangement.spacedBy(Spacing.tiny)
        ) {
            Text(
                text = stringResource(labelTitleId),
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = labelText,
                style = MaterialTheme.typography.bodyLarge
            )
        }
        HorizontalDivider()
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        DataLabel(
            labelTitleId = Res.string.toolbar_back_button_content_description,
            labelText = "teste"
        )
    }
}