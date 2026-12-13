package at.lukas.sbhome.todo

import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class TodoAbgleicherTest {
    @Test
    fun seiteLesenOhneMeta() {
        val t = TodoAbgleicher.teilLesen(
            """{"page":1,"perPage":500,"totalPages":2,"totalItems":2,"items":[
              {"id":"a1","collectionId":"x","collectionName":"todo_aufgaben","titel":"Brot"},{"titel":"ohne Id"}]}""",
        )
        assertEquals(2, t.gesamtSeiten)
        assertEquals(1, t.items.size)
        val o = TodoAbgleicher.ohneMeta(t.items[0])
        assertEquals(setOf("id", "titel"), o.keys)
        assertEquals(JsonPrimitive("Brot"), o["titel"])
    }
}
