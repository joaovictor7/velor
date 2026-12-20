package app.velor.core.domain.finance.model

import kotlinx.datetime.LocalDate

data class AccountDraft(
    val id: String? = null,
    val name: String,
    val sigla: String,
    val kind: AccountKind,
    val currency: String? = null,
    val openingBalanceCents: Long,
    val openingDate: LocalDate,
    val includeInTotal: Boolean,
    val settleInstallments: Boolean,
    val statementClosingDay: Int? = null,
    val institutionIspb: String?,
    val creating: Boolean = id == null,
)
