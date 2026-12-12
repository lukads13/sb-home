package at.lukas.sbhome.core.daten

import org.junit.Assert.assertEquals
import org.junit.Test

class PocketBaseJsonTest {
    @Test
    fun anmeldungLesen() {
        val a = PocketBaseJson.anmeldungLesen("""{"token":"xyz","record":{"id":"u1","email":"lukas@heimserver.lan"}}""")
        assertEquals("xyz", a.token)
        assertEquals("u1", a.record.id)
    }

    @Test
    fun profileHabenIhrKonto() {
        assertEquals("juliane@heimserver.lan", Profil.Juliane.konto)
    }
}
