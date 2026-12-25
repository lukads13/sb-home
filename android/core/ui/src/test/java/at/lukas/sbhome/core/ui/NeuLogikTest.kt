package at.lukas.sbhome.core.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class NeuLogikTest {
    /** Ein Freitag. */
    private val heute = LocalDate.of(2026, 12, 25)

    private fun pruefen(text: String, titel: String, tag: LocalDate?, zeit: LocalTime? = null) {
        val n = NeuLogik.lesen(text, heute)
        assertEquals(Triple(titel, tag, zeit), Triple(n.titel, n.tag, n.zeit))
    }

    @Test
    fun verstehtTage() {
        pruefen("Milch kaufen", "Milch kaufen", null)
        pruefen("morgen Milch kaufen", "Milch kaufen", heute.plusDays(1))
        pruefen("Paket abholen heute", "Paket abholen", heute)
        pruefen("Zahnarzt am Montag", "Zahnarzt", LocalDate.of(2026, 12, 28))
        // Heute ist Freitag, gemeint ist der nächste
        pruefen("Freitag Oma anrufen", "Oma anrufen", LocalDate.of(2027, 1, 1))
        pruefen("Raclette am 31.12.", "Raclette", LocalDate.of(2026, 12, 31))
        pruefen("Steuer 15.2.", "Steuer", LocalDate.of(2027, 2, 15))
        pruefen("Hochzeit 5.6.2027 in Graz", "Hochzeit in Graz", LocalDate.of(2027, 6, 5))
    }

    @Test
    fun verstehtUhrzeiten() {
        pruefen("Zahnarzt morgen um 15 Uhr", "Zahnarzt", heute.plusDays(1), LocalTime.of(15, 0))
        pruefen("Elternabend 18:30", "Elternabend", null, LocalTime.of(18, 30))
        pruefen("Zahnarzt Mittwoch, 8.15 Uhr", "Zahnarzt", LocalDate.of(2026, 12, 30), LocalTime.of(8, 15))
        assertEquals("Anrufen um 15 Uhr", NeuLogik.lesen("morgen anrufen um 15 Uhr", heute).titelMitZeit)
    }

    @Test
    fun laesstAnderesStehen() {
        pruefen("Karte „Guten Morgen“ schreiben", "Karte „Guten Morgen“ schreiben", null)
        pruefen("Montagsmaler spielen", "Montagsmaler spielen", null)
        pruefen("Version 1.12.3 testen", "Version 1.12.3 testen", null)
        pruefen("99.99. kaufen", "99.99. kaufen", null)
        pruefen("2.5 kg Mehl", "2.5 kg Mehl", null)
        pruefen("Freitag", "Freitag", LocalDate.of(2027, 1, 1))
        assertEquals("https://beispiel.at/a", NeuLogik.lesen("schau https://beispiel.at/a.", heute).url)
    }
}
