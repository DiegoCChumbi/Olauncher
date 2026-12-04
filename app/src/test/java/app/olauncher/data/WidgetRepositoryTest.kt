package app.olauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetRepositoryTest {

    @Test
    fun serializeAndDeserialize_preservesIdsAndClampsHeight() {
        val widgets = listOf(
            WidgetItem(appWidgetId = 10, heightDp = 240),
            WidgetItem(appWidgetId = 11, heightDp = 40),
            WidgetItem(appWidgetId = 12, heightDp = 900)
        )

        val json = WidgetRepository.serialize(widgets)
        val restored = WidgetRepository.deserialize(json)

        assertEquals(3, restored.size)
        assertEquals(WidgetItem(10, 240), restored[0])
        assertEquals(WidgetRepository.MIN_HEIGHT_DP, restored[1].heightDp)
        assertEquals(WidgetRepository.MAX_HEIGHT_DP, restored[2].heightDp)
    }

    @Test
    fun deserializeInvalidJson_returnsEmptyList() {
        assertTrue(WidgetRepository.deserialize("").isEmpty())
        assertTrue(WidgetRepository.deserialize("invalid").isEmpty())
    }
}
