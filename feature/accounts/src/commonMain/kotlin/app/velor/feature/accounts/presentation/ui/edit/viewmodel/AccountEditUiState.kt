package app.velor.feature.accounts.presentation.ui.edit.viewmodel

import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.Institution
import app.velor.core.ui.util.FormStatus

internal data class AccountForm(
    val name: String = "",
    val sigla: String = "",
    val kind: AccountKind = AccountKind.CHECKING,
    val currency: String = FinanceLimits.DEFAULT_CURRENCY,
    val balanceMagnitudeCents: Long = 0L,
    val balanceNegative: Boolean = false,
    val includeInTotal: Boolean = true,
    val statementClosingDay: Int? = null,
    val institutionIspb: String? = null,
)

internal data class AccountEditUiState(
    val loaded: Boolean = false,
    val notFound: Boolean = false,
    val loadFailed: Boolean = false,
    val isNew: Boolean = true,
    val form: AccountForm = AccountForm(),
    val initialForm: AccountForm = AccountForm(),
    val balancePrefilled: Boolean = false,
    val balanceSignChosen: Boolean = false,
    val institutionAvailable: Boolean = false,
    val bankGrid: List<Institution> = emptyList(),
    val institutionQuery: String = "",
    val institutionResults: List<Institution> = emptyList(),
    val institutionResultsTruncated: Boolean = false,
    val institutionPickerVisible: Boolean = false,
    val balanceSheetVisible: Boolean = false,
    val currencySheetVisible: Boolean = false,
    val closingSheetVisible: Boolean = false,
    val currencyLocked: Boolean = false,
    val siglaTaken: Boolean = false,
    val nameError: Boolean = false,
    val siglaError: Boolean = false,
    val saveFailed: Boolean = false,
    val logoUrl: String? = null,
    val archived: Boolean = false,
    val canDelete: Boolean = false,
    val deleteConfirmVisible: Boolean = false,
    val busy: Boolean = false,
    val deleting: Boolean = false,
    val leaving: Boolean = false,
    val archiveAfterDiscard: Boolean = false,
    val formStatus: FormStatus = FormStatus(),
) {
    val saving get() = formStatus.saving

    val saved get() = formStatus.saved

    val closed get() = formStatus.closed

    val discardConfirmVisible get() = formStatus.discardConfirmVisible

    val dirty get() = form != initialForm && !notFound && !leaving

    val canManage get() = !isNew && loaded && !notFound && !loadFailed

    val siglaWarning get() = siglaTaken && !siglaError && logoUrl == null

    val idle get() = !busy && !leaving && !saving && !saved && !closed

    val selectedBankIndex get() = bankGrid.indexOfFirst { it.ispb == form.institutionIspb }.takeIf { it >= 0 }

    val typedInstitutionName get() = institutionQuery.trim().take(FinanceLimits.NAME_MAX_LENGTH).trim()

    val offersTypedName get() = institutionResults.isEmpty() && typedInstitutionName.isNotEmpty()

    val showSettleInstallments get() = form.kind.allowsInstallmentSettlement || form.statementClosingDay != null

    val settleWillTurnOff get() = form.statementClosingDay != null && !form.kind.allowsInstallmentSettlement

    val statementTurnsOn
        get() = !isNew && form.statementClosingDay != null && initialForm.statementClosingDay == null &&
            form.kind.allowsInstallmentSettlement

    val statementTurnsOff
        get() = !isNew && initialForm.statementClosingDay != null && form.statementClosingDay == null
}
