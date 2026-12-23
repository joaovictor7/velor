package app.velor.core.auth.usecase

import app.velor.core.domain.model.bff.BffHealthResult
import app.velor.core.domain.repository.BffHealthRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class WarmUpServerUseCaseTest {

    private class FakeClock : Clock {
        var time = Instant.fromEpochSeconds(1_000_000)
        override fun now() = time
    }

    private class FakeHealth : BffHealthRepository {
        var calls = 0
        var answer: suspend () -> BffHealthResult = { BffHealthResult.Ok }

        override suspend fun check(baseUrl: String?): BffHealthResult {
            calls++
            return answer()
        }
    }

    private val clock = FakeClock()
    private val health = FakeHealth()

    private fun TestScope.useCase() = WarmUpServerUseCase(health, backgroundScope, clock)

    private fun TestScope.wake(warmUp: WarmUpServerUseCase) {
        warmUp()
        runCurrent()
    }

    @Test
    fun `only one call runs at a time`() = runTest {
        val gate = CompletableDeferred<BffHealthResult>()
        health.answer = { gate.await() }
        val useCase = useCase()

        wake(useCase)
        clock.time += 10.minutes
        wake(useCase)

        assertEquals(1, health.calls)
    }

    @Test
    fun `calls again only after the interval`() = runTest {
        val useCase = useCase()

        wake(useCase)
        clock.time += 4.minutes
        wake(useCase)
        assertEquals(1, health.calls)

        clock.time += 1.minutes
        wake(useCase)
        assertEquals(2, health.calls)
    }

    @Test
    fun `a failure is ignored and counts for the interval`() = runTest {
        health.answer = { throw IllegalStateException("broken") }
        val useCase = useCase()

        wake(useCase)
        wake(useCase)

        assertEquals(1, health.calls)
    }

    @Test
    fun `without a configured server the next entry tries again`() = runTest {
        health.answer = { BffHealthResult.NotConfigured }
        val useCase = useCase()

        wake(useCase)
        wake(useCase)

        assertEquals(2, health.calls)
    }
}
