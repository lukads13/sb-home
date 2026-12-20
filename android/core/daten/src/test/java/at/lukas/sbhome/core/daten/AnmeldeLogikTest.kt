package at.lukas.sbhome.core.daten

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnmeldeLogikTest {
    @Test
    fun ohneAnmeldungAbgemeldet() {
        assertEquals(AnmeldeStand.Abgemeldet, AnmeldeLogik.stand(null, false, Profil.Lukas, false))
        assertEquals(AnmeldeStand.Abgemeldet, AnmeldeLogik.stand(Profil.Lukas, false, Profil.Lukas, false))
    }

    @Test
    fun bestehendeAnmeldungGiltOhneNeueEingabe() {
        // Migration: Profil und Passwort von früher, Profil des Handys passt
        assertEquals(AnmeldeStand.Angemeldet(Profil.Lukas), AnmeldeLogik.stand(Profil.Lukas, true, Profil.Lukas, false))
        // Profil des Handys noch nicht gewählt: Anmeldung gilt (die Hülle übernimmt ihr Profil)
        assertEquals(AnmeldeStand.Angemeldet(Profil.Juliane), AnmeldeLogik.stand(Profil.Juliane, true, null, false))
    }

    @Test
    fun anmeldungEinesAnderenProfilsGiltNicht() {
        assertEquals(AnmeldeStand.Abgemeldet, AnmeldeLogik.stand(Profil.Lukas, true, Profil.Juliane, false))
    }

    @Test
    fun abgelehntesPasswort() {
        assertEquals(AnmeldeStand.PasswortFalsch(Profil.Lukas), AnmeldeLogik.stand(Profil.Lukas, true, Profil.Lukas, true))
    }

    @Test
    fun seiteKommtEinmalSolangeAbgemeldet() {
        assertTrue(AnmeldeLogik.fragen(AnmeldeStand.Abgemeldet, gefragt = false))
        assertFalse(AnmeldeLogik.fragen(AnmeldeStand.Abgemeldet, gefragt = true))
        assertFalse(AnmeldeLogik.fragen(AnmeldeStand.Angemeldet(Profil.Lukas), gefragt = false))
        assertFalse(AnmeldeLogik.fragen(AnmeldeStand.PasswortFalsch(Profil.Lukas), gefragt = false))
    }
}
