package app.velor.core.auth.data.session

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class WebSessionStoresTest {

    @Test
    fun `GIVEN the discarding store WHEN writing THEN nothing is kept`() = runTest {
        val store = DiscardingSecureStringStore()

        store.put("summary")

        assertNull(store.get())
        assertFalse(store.isPersistent)
    }

    @Test
    fun `GIVEN the browser storage WHEN writing and removing THEN the value follows`() {
        val store = LocalStorageTabStore()

        store.put("velor_test_key", "value")
        assertEquals("value", store.get("velor_test_key"))
        store.put("velor_test_key", null)

        assertNull(store.get("velor_test_key"))
    }
}
