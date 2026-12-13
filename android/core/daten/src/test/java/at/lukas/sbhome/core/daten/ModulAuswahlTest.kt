package at.lukas.sbhome.core.daten

import org.junit.Assert.assertEquals
import org.junit.Test

class ModulAuswahlTest {
    private val alle = listOf("fotos", "todo", "kalender", "leseliste")
    private val vorgabe = setOf("fotos", "todo", "kalender")

    private fun ModulAuswahl.ordnen() = anordnen(alle, vorgabe)

    @Test
    fun ohneAnpassungGeltenDieVorgaben() {
        val a = ModulAuswahl().ordnen()
        assertEquals(listOf("fotos", "todo", "kalender"), a.leiste)
        assertEquals(listOf("leseliste"), a.mehr)
        assertEquals(emptyList<String>(), a.aus)
    }

    @Test
    fun hoechstensDreiInDerLeiste() {
        val a = ModulAuswahl(leiste = listOf("leseliste", "fotos", "todo", "kalender")).ordnen()
        assertEquals(listOf("leseliste", "fotos", "todo"), a.leiste)
        assertEquals(listOf("kalender"), a.mehr)
    }

    @Test
    fun volleLeisteNimmtNichtsAuf() {
        val a = ModulAuswahl().ordnen()
        assertEquals(a.leiste, a.inLeiste("leseliste", true).ordnen().leiste)
    }

    @Test
    fun ausblendenNimmtAusDerLeiste() {
        val a = ModulAuswahl().ordnen().anzeigen("todo", false).ordnen()
        assertEquals(listOf("fotos", "kalender"), a.leiste)
        assertEquals(listOf("leseliste"), a.mehr)
        assertEquals(listOf("todo"), a.aus)
        val b = a.anzeigen("todo", true).ordnen()
        assertEquals(listOf("todo", "leseliste"), b.mehr)
    }

    @Test
    fun nachMehrUndZurueckInDieLeiste() {
        val a = ModulAuswahl().ordnen().inLeiste("fotos", false).ordnen()
        assertEquals(listOf("todo", "kalender"), a.leiste)
        val b = a.inLeiste("leseliste", true).ordnen()
        assertEquals(listOf("todo", "kalender", "leseliste"), b.leiste)
        assertEquals(listOf("fotos"), b.mehr)
    }

    @Test
    fun verschiebenInDerLeiste() {
        val a = ModulAuswahl().ordnen()
        assertEquals(listOf("todo", "fotos", "kalender"), a.verschieben("todo", -1).ordnen().leiste)
        assertEquals(a.leiste, a.verschieben("fotos", -1).ordnen().leiste)
        assertEquals(a.leiste, a.verschieben("kalender", 1).ordnen().leiste)
    }

    @Test
    fun neuesModulErscheintUnterMehr() {
        val gespeichert = ModulAuswahl(leiste = listOf("fotos", "kalender"))
        val a = gespeichert.anordnen(alle + "musik", vorgabe + "musik")
        assertEquals(listOf("fotos", "kalender"), a.leiste)
        assertEquals(listOf("todo", "leseliste", "musik"), a.mehr)
    }

    @Test
    fun unbekannteIdsFallenWeg() {
        val a = ModulAuswahl(leiste = listOf("alt", "fotos"), aus = setOf("alt")).ordnen()
        assertEquals(listOf("fotos"), a.leiste)
        assertEquals(emptyList<String>(), a.aus)
    }
}
