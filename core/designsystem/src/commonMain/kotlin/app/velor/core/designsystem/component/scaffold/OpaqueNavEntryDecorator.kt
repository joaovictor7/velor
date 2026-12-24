package app.velor.core.designsystem.component.scaffold

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavEntryDecorator
import app.velor.core.designsystem.component.sheet.isSheet
import app.velor.core.designsystem.theme.VelorTheme

/**
 * Gives every entry but the sheets an opaque background, so a screen never shows through the one animating over or
 * under it.
 */
@Composable
fun <T : Any> rememberOpaqueNavEntryDecorator(): NavEntryDecorator<T> = remember {
    NavEntryDecorator(
        decorate = { entry ->
            if (entry.isSheet) {
                entry.Content()
            } else {
                Box(modifier = Modifier.fillMaxSize().background(VelorTheme.colors.bg)) { entry.Content() }
            }
        },
    )
}
