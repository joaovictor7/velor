package app.velor.core.designsystem.component.badge

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AttentionDotBoxTest {

    @Test
    fun `the spoken name changes only while the dot is visible and a description exists`() {
        assertEquals("Settings. Sync needs attention", attentionDescription(true, "Settings. Sync needs attention"))
        assertNull(attentionDescription(false, "Settings. Sync needs attention"))
        assertNull(attentionDescription(true, null))
    }
}
