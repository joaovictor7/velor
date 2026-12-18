package app.velor.core.ui.extension

import app.velor.core.ui.interfaces.UiState

val <T> UiState<T>.uiStateValue get() = uiState.value