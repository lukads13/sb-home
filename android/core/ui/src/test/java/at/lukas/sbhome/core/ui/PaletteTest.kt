package at.lukas.sbhome.core.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Prinzip 9: Text hat mindestens 4,5:1 Kontrast, in jedem Theme. */
class PaletteTest {
    @After
    fun zurueck() {
        Aussehen.thema = ThemaWahl.Hell
        Aussehen.umschlag = UmschlagWahl.Lila
        Aussehen.handyDunkel = false
    }

    private fun kontrast(a: Color, b: Color): Float {
        val (hell, dunkel) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hell + 0.05f) / (dunkel + 0.05f)
    }

    @Test
    fun schriftIstInJedemThemeLesbar() {
        for (t in ThemaWahl.entries) {
            Aussehen.thema = t
            fun lesbar(was: String, schrift: Color, grund: Color) = kontrast(schrift, grund).let { assertTrue("$t, $was: $it", it >= 4.5f) }
            val module = with(Farben) { listOf(Todo, Kalender, Notizen, Leseliste, Fotos) }
            val flaechen = with(Farben) { listOf(TodoHell, KalenderHell, NotizenHell, LeselisteHell, FotosHell) }
            for ((name, grund) in listOf("Blatt" to Farben.Blatt, "Nebel" to Farben.Nebel)) {
                lesbar("Tinte auf $name", Farben.Tinte, grund)
                lesbar("leise auf $name", Farben.TextLeise, grund)
                module.forEachIndexed { i, f -> lesbar("Modul $i auf $name", f, grund) }
            }
            lesbar("Tinte auf Auswahl", Farben.Tinte, Farben.Auswahl)
            lesbar("leise auf Auswahl", Farben.TextLeise, Farben.Auswahl)
            lesbar("Bibliothek auf Auswahl", Farben.Leseliste, Farben.Auswahl)
            lesbar("Kalender auf Heute", Farben.Kalender, Farben.HeuteStark)
            lesbar("Fehler", Farben.Fehler, Farben.Blatt)
            (flaechen + Farben.LascheAllgemein + Farben.Warnung).forEachIndexed { i, f -> lesbar("Schrift auf Fläche $i", Farben.AufFarbe, f) }
            (flaechen + Farben.AufDunkel + Farben.TinteGedaempft).forEachIndexed { i, f -> lesbar("Leiste $i", f, Farben.Leiste) }
            for (u in UmschlagWahl.entries) { Aussehen.umschlag = u; lesbar("Umschlag $u", Farben.AufDunkel, Farben.Umschlag) }
        }
    }

    @Test
    fun wieDasHandyFolgtDemHandy() {
        Aussehen.thema = ThemaWahl.Handy
        assertEquals(false, Farben.dunkel)
        Aussehen.handyDunkel = true
        assertEquals(true, Farben.dunkel)
        Aussehen.thema = ThemaWahl.Hell
        assertEquals(false, Farben.dunkel)
    }

    @Test
    fun schwarzWeissKommtOhneFarbeAus() {
        Aussehen.thema = ThemaWahl.SchwarzWeiss
        val alle = with(Farben) {
            listOf(
                Umschlag, Blatt, Tinte, TextLeise, AufFarbe, Leiste, TinteGedaempft, Nebel, Linie, Auswahl, Verbunden, Warnung, Fehler, LascheAllgemein, HeuteZart, HeuteStark,
                Wolke, Todo, Kalender, Notizen, Leseliste, Fotos, TodoHell, KalenderHell, NotizenHell, LeselisteHell, FotosHell, imTheme(Color(0xFFE67C73)),
            )
        }
        alle.forEach { assertTrue("$it", it.red == it.green && it.green == it.blue) }
        Aussehen.thema = ThemaWahl.Hell
        assertEquals(Color(0xFFE67C73), Farben.imTheme(Color(0xFFE67C73)))
    }
}
