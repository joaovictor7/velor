package app.velor.core.domain.finance.model

sealed interface FinanceError {
    data object InvalidName : FinanceError
    data object InvalidSigla : FinanceError
    data object InvalidIcon : FinanceError
    data object InvalidCurrency : FinanceError
    data object CurrencyLocked : FinanceError
    data object CurrencyMismatch : FinanceError
    data object MissingCounterAmount : FinanceError
    data object InvalidCounterAmount : FinanceError
    data object UnexpectedCounterAmount : FinanceError
    data object InvalidSettleFrom : FinanceError
    data object InvalidStatementClosingDay : FinanceError
    data object StatementNotEnabled : FinanceError
    data object StatementMoveBlocked : FinanceError
    data object InvalidInstitution : FinanceError
    data object ZeroAmount : FinanceError
    data object InvalidAmountSign : FinanceError
    data object DescriptionTooLong : FinanceError
    data object MissingCategory : FinanceError
    data object UnexpectedCategory : FinanceError
    data object MissingCounterAccount : FinanceError
    data object UnexpectedCounterAccount : FinanceError
    data object SameAccount : FinanceError
    data object InvalidSeriesLink : FinanceError
    data object InvalidInstallmentCount : FinanceError
    data object AmountTooSmallForInstallments : FinanceError
    data object InstallmentMustBeExpense : FinanceError
    data object InvalidDayOfMonth : FinanceError
    data object MonthlyStartTooOld : FinanceError
    data object EndBeforeStart : FinanceError
    data object OccurrenceNotInSeries : FinanceError
    data object OccurrenceSettled : FinanceError
    data object SeriesTypeLocked : FinanceError
    data object InstallmentCountLocked : FinanceError
    data object ScopeNotAllowed : FinanceError
    data object AdjustmentTypeLocked : FinanceError
    data object AdjustmentAccountLocked : FinanceError
    data object NoBalanceDifference : FinanceError
    data object AccountNotFound : FinanceError
    data object CategoryNotFound : FinanceError
    data object FlowLocked : FinanceError
    data object TransactionNotFound : FinanceError
    data object NotEditableTransaction : FinanceError
    data object FutureSettlement : FinanceError
    data object NoChange : FinanceError
}
