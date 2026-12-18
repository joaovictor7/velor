package app.velor.core.designsystem.composition

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlin.js.ExperimentalWasmJsInterop

@Composable
internal actual fun rememberSystemReduceMotion(): Boolean = remember { prefersReducedMotion() }

@OptIn(ExperimentalWasmJsInterop::class)
private fun prefersReducedMotion(): Boolean = js("window.matchMedia('(prefers-reduced-motion: reduce)').matches")
