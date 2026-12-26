package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import app.velor.core.domain.finance.model.AmountInput

internal fun TransactionEditViewModel.typeKey(digits: String) =
    setAmount(uiState.value.form.amount.let { it.typed(it.typedText + digits) })

internal fun TransactionEditViewModel.eraseKey() =
    setAmount(uiState.value.form.amount.let { it.typed(it.typedText.dropLast(1)) })

internal fun TransactionEditViewModel.flipSign() = setAmount(uiState.value.form.amount.flipped())

internal fun TransactionEditViewModel.typeCounter(digits: String) =
    digits.forEach { digit ->
        setCounterAmount(uiState.value.form.counterAmount.let { it.typed(it.typedText + digit) })
    }

private fun AmountInput.flipped() =
    typed(if (typedText.startsWith("-")) typedText.drop(1) else "-$typedText")
