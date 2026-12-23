package app.velor.shared.presentation.ui.main

import androidx.navigation3.ui.defaultPopTransitionSpec
import androidx.navigation3.ui.defaultPredictivePopTransitionSpec
import androidx.navigation3.ui.defaultTransitionSpec

internal actual fun platformNavTransitions() = NavTransitions(
    forward = defaultTransitionSpec(),
    pop = defaultPopTransitionSpec(),
    predictivePop = defaultPredictivePopTransitionSpec(),
)
