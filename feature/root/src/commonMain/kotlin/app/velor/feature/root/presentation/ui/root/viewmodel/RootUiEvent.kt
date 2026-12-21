package app.velor.feature.root.presentation.ui.root.viewmodel

internal sealed interface RootUiEvent {
    data object RecoverDatabaseFailed : RootUiEvent

    data object RestoreOffline : RootUiEvent
}
