package app.velor.feature.transactions.presentation.ui.ledger

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import app.velor.core.designsystem.component.textfield.SearchField
import app.velor.core.designsystem.component.textfield.rememberSyncedTextFieldState
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.ui.interfaces.Intent
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerIntent
import app.velor.feature.transactions.presentation.ui.ledger.viewmodel.LedgerIntentReceiver
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.ledger_search_hint
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun LedgerSearchField(
    query: String,
    autoFocus: Boolean,
    onExecuteIntent: (Intent<LedgerIntentReceiver>) -> Unit,
) {
    val queryState = rememberSyncedTextFieldState(query) { onExecuteIntent(LedgerIntent.SetQuery(it)) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (autoFocus) focusRequester.requestFocus() }
    SearchField(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = VelorTheme.spacing.sm)
            .focusRequester(focusRequester),
        state = queryState,
        placeholderText = stringResource(Res.string.ledger_search_hint),
    )
}
