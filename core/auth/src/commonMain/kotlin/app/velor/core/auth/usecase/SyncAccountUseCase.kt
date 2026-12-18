package app.velor.core.auth.usecase

import app.velor.core.domain.model.auth.Account
import app.velor.core.domain.repository.AccountRepository

class SyncAccountUseCase(private val accountRepository: AccountRepository) {
    suspend operator fun invoke(): Account = accountRepository.syncAccount()
}
