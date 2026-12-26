package app.velor.feature.transactions.presentation.ui.edit.viewmodel

internal fun TransactionEditViewModel.typeKey(digits: String) =
    setAmount(uiState.value.form.amount.let { it.typed(it.typedText + digits) })

internal fun TransactionEditViewModel.eraseKey() =
    setAmount(uiState.value.form.amount.let { it.typed(it.typedText.dropLast(1)) })

internal fun TransactionEditViewModel.flipSign() = setAmount(uiState.value.form.amount.toggleSign())

internal fun TransactionEditViewModel.typeCounter(digits: String) =
    digits.forEach { digit ->
        setCounterAmount(uiState.value.form.counterAmount.let { it.typed(it.typedText + digit) })
    }
