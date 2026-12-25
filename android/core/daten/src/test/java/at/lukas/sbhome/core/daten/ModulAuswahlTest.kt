package at.lukas.sbhome.core.daten

import org.junit.Assert.assertEquals
import org.junit.Test

class ModulAuswahlTest {
    private val alle = listOf("todo", "kalender", "notizen", "leseliste", "fotos")

    private fun ModulAuswahl.ordnen() = anordnen(alle)

    @Test
    fun ohneAnpassungGiltDieReihenfolgeDesCodes() {
        val a = ModulAuswahl().ordnen()
        assertEquals(alle, a.laschen)
        assertEquals(emptyList<String>(), a.aus)
    }

    @Test
    fun alteLeisteStehtObenDerRestFolgt() {
        val a = ModulAuswahl(reihe = listOf("fotos", "kalender"), aus = setOf("notizen")).ordnen()
        assertEquals(listOf("fotos", "kalender", "todo", "leseliste"), a.laschen)
        assertEquals(listOf("notizen"), a.aus)
    }

    @Test
    fun ausblendenUndWiederEinblenden() {
        val a = ModulAuswahl().ordnen().anzeigen("todo", false).ordnen()
        assertEquals(listOf("kalender", "notizen", "leseliste", "fotos"), a.laschen)
        assertEquals(listOf("todo"), a.aus)
        val b = a.anzeigen("todo", true).ordnen()
        assertEquals(listOf("kalender", "notizen", "leseliste", "fotos", "todo"), b.laschen)
        assertEquals(emptyList<String>(), b.aus)
    }

    @Test
    fun ausgeblendetesInDerReiheBleibtAus() {
        val a = ModulAuswahl(reihe = listOf("fotos", "todo"), aus = setOf("fotos")).ordnen()
        assertEquals("todo", a.laschen.first())
        assertEquals(listOf("fotos"), a.aus)
    }

    @Test
    fun verschieben() {
        val a = ModulAuswahl().ordnen()
        assertEquals(listOf("kalender", "todo", "notizen", "leseliste", "fotos"), a.verschieben("kalender", -1).ordnen().laschen)
        assertEquals(a.laschen, a.verschieben("todo", -1).ordnen().laschen)
        assertEquals(a.laschen, a.verschieben("fotos", 1).ordnen().laschen)
    }

    @Test
    fun neuesModulKommtUntenDazu() {
        val a = ModulAuswahl(reihe = alle.reversed()).anordnen(alle + "musik")
        assertEquals(alle.reversed() + "musik", a.laschen)
    }

    @Test
    fun unbekannteIdsFallenWeg() {
        val a = ModulAuswahl(reihe = listOf("alt", "fotos"), aus = setOf("alt")).ordnen()
        assertEquals("fotos", a.laschen.first())
        assertEquals(alle.toSet(), a.laschen.toSet())
        assertEquals(emptyList<String>(), a.aus)
    }
}
