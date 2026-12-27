package app.velor.core.designsystem.component.ledger

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics

internal fun Modifier.selectedState(isSelected: Boolean): Modifier =
    if (isSelected) semantics { selected = true } else this
