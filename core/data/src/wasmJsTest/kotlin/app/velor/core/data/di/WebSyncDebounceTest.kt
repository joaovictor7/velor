package app.velor.core.data.di

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

class WebSyncDebounceTest {

    @Test
    fun theWebSendsTwoSecondsAfterAWrite() {
        assertEquals(2.seconds, platformSyncDebounce)
    }
}
