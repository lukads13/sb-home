package at.lukas.sbhome.core.daten

import org.junit.Assert.assertEquals
import org.junit.Test

class PinnwandLogikTest {
    @Test
    fun zuletztAngeheftetesZuerstUndNichtsDoppelt() {
        val pins = listOf(
            Pin("1", "notizen", "a", "2026-12-24T10:00:00Z"),
            Pin("2", "todo", "a", "2026-12-25T10:00:00Z"),
            Pin("3", "notizen", "a", "2026-12-25T09:00:00Z"),
        )
        assertEquals(listOf("2", "3"), PinnwandLogik.ordnen(pins).map { it.id })
    }

    @Test
    fun liestEineSeiteVomHeimserver() {
        val teil = PinnwandLogik.teilLesen("""{"page":1,"totalPages":2,"items":[{"id":"x","modul":"notizen","eintrag":"n1","angelegt":"2026-12-25T10:00:00Z","collectionId":"c"}]}""")
        assertEquals(2, teil.gesamtSeiten)
        assertEquals(Pin("x", "notizen", "n1", "2026-12-25T10:00:00Z"), teil.items.single())
    }
}
