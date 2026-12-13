package at.lukas.sbhome.core.daten

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfilSpeicherTest {
    @Test
    fun profilAusName() {
        assertEquals(Profil.Juliane, ProfilSpeicher.profilAus("Juliane"))
        assertNull(ProfilSpeicher.profilAus(null))
        assertNull(ProfilSpeicher.profilAus("Unbekannt"))
    }

    @Test
    fun anmeldungBleibtBeiGleichemProfil() {
        assertFalse(ProfilSpeicher.anmeldungLoeschen(Profil.Lukas, Profil.Lukas))
        assertFalse(ProfilSpeicher.anmeldungLoeschen(null, Profil.Juliane))
    }

    @Test
    fun anmeldungWeichtBeiAnderemProfil() {
        assertTrue(ProfilSpeicher.anmeldungLoeschen(Profil.Lukas, Profil.Juliane))
    }
}
