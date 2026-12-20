package app.velor.feature.login.presentation.ui.devserver.viewmodel

import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.InvalidateSessionUseCase
import app.velor.core.domain.model.bff.BffOverrideResult
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.domain.repository.BffHealthRepository
import app.velor.core.testing.BaseTest
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.login.analytic.screen.DevServerScreenAnalytic
import dev.mokkery.MockMode
import dev.mokkery.answering.returns
import dev.mokkery.every
import dev.mokkery.everySuspend
import dev.mokkery.matcher.any
import dev.mokkery.mock
import dev.mokkery.verifySuspend
import dev.mokkery.verify.VerifyMode
import kotlin.test.Test

class DevServerViewModelTest : BaseTest() {

    private val endpoint = mock<BffEndpointRepository>()
    private val auth = mock<AuthRepository>(MockMode.autoUnit)
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)

    private fun viewModel(override: String?): DevServerViewModel {
        every { endpoint.isOverrideAllowed } returns true
        everySuspend { endpoint.getBaseUrl() } returns "https://current.example.com"
        everySuspend { endpoint.getOverride() } returns override
        everySuspend { endpoint.setOverride(any()) } returns BffOverrideResult.Saved("https://other.example.com")
        everySuspend { endpoint.clearOverride() } returns Unit
        return DevServerViewModel(
            analyticSender = analyticSender,
            bffEndpointRepository = endpoint,
            bffHealthRepository = mock<BffHealthRepository>(),
            invalidateSessionUseCase = InvalidateSessionUseCase(auth),
            asyncTaskUtils = AsyncTaskUtils(analyticSender, DevServerScreenAnalytic),
        )
    }

    @Test
    fun `GIVEN a new host WHEN saving THEN the address is written before the session is invalidated`() {
        viewModel(override = null).save("https://other.example.com")

        verifySuspend(VerifyMode.order) {
            endpoint.setOverride("https://other.example.com")
            auth.invalidateSession()
        }
    }

    @Test
    fun `GIVEN the same host WHEN saving THEN the session is kept`() {
        viewModel(override = null).save("https://current.example.com")

        verifySuspend(VerifyMode.not) { auth.invalidateSession() }
    }

    @Test
    fun `GIVEN an override WHEN restoring the default THEN it is cleared before the session is invalidated`() {
        viewModel(override = "https://other.example.com").restoreDefault()

        verifySuspend(VerifyMode.order) {
            endpoint.clearOverride()
            auth.invalidateSession()
        }
    }
}
