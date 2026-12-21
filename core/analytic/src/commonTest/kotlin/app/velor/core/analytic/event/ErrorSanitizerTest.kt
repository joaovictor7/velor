package app.velor.core.analytic.event

import app.velor.core.analytic.datasource.AnalyticsDataSource
import app.velor.core.analytic.repository.AnalyticsRepository
import app.velor.core.analytic.sender.AnalyticSenderImpl
import app.velor.core.common.error.ReportableMessage
import app.velor.core.domain.enums.BuildType
import app.velor.core.domain.enums.Flavor
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.buildconfig.BuildConfigModel
import app.velor.core.domain.provider.BuildConfigProvider
import app.velor.core.testing.BaseTest
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ErrorSanitizerTest : BaseTest() {

    private val reported = mutableListOf<Throwable>()
    private val sentParams = mutableListOf<Map<String, String>>()

    private val sender = AnalyticSenderImpl(
        AnalyticsRepository(
            object : AnalyticsDataSource {
                override fun logEvent(tag: String, params: Map<String, String>) = Unit

                override fun logNonFatalError(tag: String, throwable: Throwable, params: Map<String, String>) {
                    reported += throwable
                    sentParams += params
                }
            }
        ),
        object : BuildConfigProvider {
            override val buildConfig = BuildConfigModel(
                applicationId = "app.velor.test",
                versionName = "1",
                versionCode = 1,
                buildType = BuildType.RELEASE,
                flavor = Flavor.PRODUCTION,
                platform = "android",
                osVersion = "1",
            )
        },
    )

    @Test
    fun `an exception with a renamed class carrying a marker leaks it nowhere`() = runTest {
        val error = a("body $MARKER", cause = b("cause $MARKER")).also { it.addSuppressed(a("suppressed $MARKER")) }

        sender.sendErrorEvent(ErrorAnalyticEvent(error))

        assertEquals(1, reported.size)
        assertFalse(everythingThatLeft().any { MARKER in it })
    }

    @Test
    fun `a marker deep in a long chain of causes is gone too`() = runTest {
        var error: Throwable = a("root $MARKER")
        repeat(20) { error = b("wrapper $MARKER", error) }

        sender.sendErrorEvent(ErrorAnalyticEvent(error))

        assertFalse(everythingThatLeft().any { MARKER in it })
    }

    @Test
    fun `the report keeps the type of the exception and of its cause`() = runTest {
        sender.sendErrorEvent(ErrorAnalyticEvent(Plain("body $MARKER", cause = Other("cause $MARKER"))))

        val text = reported.single().stackTraceToString()
        assertEquals("Plain", sentParams.single()["message"])
        assertTrue(text.contains("Plain"))
        assertTrue(text.contains("Other"))
    }

    @Test
    fun `an exception that marks its message as reportable keeps it but its cause does not`() = runTest {
        sender.sendErrorEvent(ErrorAnalyticEvent(Fixed("fixed text", cause = Other("cause $MARKER"))))

        assertEquals("Fixed: fixed text", sentParams.single()["message"])
        assertFalse(everythingThatLeft().any { MARKER in it })
    }

    @Test
    fun `the sanitized copy for the local log carries no marker either`() {
        val error = a("body $MARKER", cause = b("cause $MARKER")).also { it.addSuppressed(a("suppressed $MARKER")) }

        val text = error.sanitizedForReport().stackTraceToString()

        assertFalse(MARKER in text)
    }

    @Test
    fun `an app that could not be verified is reported while an expected auth error is not`() = runTest {
        sender.sendErrorEvent(ErrorAnalyticEvent(AuthError.InvalidCredentials()))
        sender.sendErrorEvent(ErrorAnalyticEvent(AuthError.AppNotVerified()))

        assertEquals("AppNotVerified", sentParams.single()["message"])
    }

    private fun everythingThatLeft(): List<String> {
        val texts = mutableListOf<String>()
        reported.forEach { error ->
            texts += error.stackTraceToString()
            texts += error.toString()
            texts += error.message.orEmpty()
            generateSequence(error) { it.cause }.take(40).forEach { texts += it.message.orEmpty() }
            error.suppressedExceptions.forEach { texts += it.message.orEmpty() }
        }
        sentParams.forEach { texts += it.values }
        return texts
    }

    private class a(message: String, cause: Throwable? = null) : Exception(message, cause)

    private class b(message: String, cause: Throwable? = null) : IllegalStateException(message, cause)

    private class Plain(message: String, cause: Throwable? = null) : Exception(message, cause)

    private class Other(message: String) : Exception(message)

    private class Fixed(message: String, cause: Throwable? = null) : Exception(message, cause), ReportableMessage

    private companion object {
        const val MARKER = "MARKER-7f3a91"
    }
}
