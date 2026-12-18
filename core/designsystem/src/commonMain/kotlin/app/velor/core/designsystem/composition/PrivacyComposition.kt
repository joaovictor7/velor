package app.velor.core.designsystem.composition

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf

val LocalPrivacy = compositionLocalOf { false }

@Composable
fun PrivacyProvider(hidden: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPrivacy provides hidden, content = content)
}
