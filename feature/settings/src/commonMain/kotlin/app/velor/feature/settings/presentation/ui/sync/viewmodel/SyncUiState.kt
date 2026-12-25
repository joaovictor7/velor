package app.velor.feature.settings.presentation.ui.sync.viewmodel

import app.velor.feature.settings.presentation.model.SyncStatusUi

internal data class SyncUiState(val status: SyncStatusUi? = null, val dataOnDevice: Boolean = true)
