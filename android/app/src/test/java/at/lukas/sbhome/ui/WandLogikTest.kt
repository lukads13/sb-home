package at.lukas.sbhome.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class WandLogikTest {
    private val heute = LocalDate.of(2026, 12, 25)

    @Test
    fun naechsterTagZuerstUndVergangenesFaelltWeg() {
        val tage = listOf<LocalDate?>(heute.plusDays(6), null, heute.minusDays(1), heute)
        assertEquals(listOf(heute, heute.plusDays(6)), WandLogik.zaehler(tage, { it }, heute))
    }

    @Test
    fun textZumZaehler() {
        assertEquals("Heute ist es so weit", WandLogik.tageText(0))
        assertEquals("Tag bis", WandLogik.tageText(1))
        assertEquals("Tage bis", WandLogik.tageText(6))
    }
}
