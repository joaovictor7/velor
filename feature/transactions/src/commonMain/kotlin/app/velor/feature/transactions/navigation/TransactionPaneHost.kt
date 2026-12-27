package app.velor.feature.transactions.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.velor.core.router.model.NavigationModel
import app.velor.feature.transactions.presentation.ui.detail.TransactionDetailScreen
import app.velor.feature.transactions.presentation.ui.detail.viewmodel.TransactionDetailIntent
import app.velor.feature.transactions.presentation.ui.detail.viewmodel.TransactionDetailUiState
import app.velor.feature.transactions.presentation.ui.detail.viewmodel.TransactionDetailViewModel
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private const val PANE_VIEW_MODEL_KEY = "ledger_detail_pane"

@Composable
internal fun TransactionPaneHost(
    id: String,
    docked: Boolean,
    onNavigate: (NavigationModel) -> Unit,
    onClose: (String) -> Unit,
) {
    val viewModel = koinViewModel<TransactionDetailViewModel>(
        key = PANE_VIEW_MODEL_KEY,
        parameters = { parametersOf(id) },
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var shown by remember(id) { mutableStateOf(false) }
    LaunchedEffect(viewModel, id, docked) {
        viewModel.executeIntent(TransactionDetailIntent.Show(id, docked))
        shown = true
    }
    LaunchedEffect(viewModel, id) { viewModel.sendOpenScreenAnalytic() }
    TransactionDetailScreen(
        // The state of the entry shown before must not reach the screen: a finished one would close the new one.
        uiState = if (shown) uiState else TransactionDetailUiState(),
        uiEvent = viewModel.uiEvent,
        onExecuteIntent = viewModel::executeIntent,
        // The pane has no entry in the back stack to replace, so what it opens goes on top of the list.
        onNavigate = { onNavigate(it.copy(navigationMode = null)) },
        onBack = { onClose(id) },
        docked = docked,
    )
}
