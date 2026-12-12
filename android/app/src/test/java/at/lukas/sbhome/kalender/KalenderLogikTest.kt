package at.lukas.sbhome.kalender

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class KalenderLogikTest {
    private val zone = ZoneId.of("Europe/Vienna")
    private val heute = LocalDate.of(2026, 12, 12)

    private fun um(stunde: Int, minute: Int = 0, tag: LocalDate = heute) =
        ZonedDateTime.of(tag, LocalTime.of(stunde, minute), zone)

    private fun termin(id: Long, beginn: ZonedDateTime, ende: ZonedDateTime, ganztags: Boolean = false) =
        Termin(id, "T$id", beginn, ende, ganztags, "Privat")

    @Test
    fun anteilAufDerTageslinie() {
        assertEquals(0f, KalenderLogik.anteil(LocalTime.of(5, 0)), 0.001f)
        assertEquals(0f, KalenderLogik.anteil(LocalTime.of(6, 0)), 0.001f)
        assertEquals(0.5f, KalenderLogik.anteil(LocalTime.of(15, 0)), 0.001f)
        assertEquals(2f / 3f, KalenderLogik.anteil(LocalTime.of(18, 0)), 0.001f)
    }

    @Test
    fun andereTageLiegenAmRand() {
        assertEquals(0f, KalenderLogik.anteilAm(heute, um(20, tag = heute.minusDays(1))), 0.001f)
        assertEquals(1f, KalenderLogik.anteilAm(heute, um(1, tag = heute.plusDays(1))), 0.001f)
    }

    @Test
    fun vorbeiFaelltWegGanztagsZuerst() {
        val vorbei = termin(1, um(9), um(10))
        val abend = termin(2, um(18), um(19))
        val ganztags = termin(3, um(0), um(0, tag = heute.plusDays(1)), ganztags = true)
        val morgen = termin(4, um(14, tag = heute.plusDays(1)), um(15, tag = heute.plusDays(1)))
        val liste = KalenderLogik.alsNaechstes(listOf(morgen, vorbei, abend, ganztags), jetzt = um(17, 20))
        assertEquals(listOf(3L, 2L, 4L), liste.map { it.id })
    }

    @Test
    fun zeitTextJeNachTag() {
        assertEquals("18:00", KalenderLogik.zeitText(termin(1, um(18), um(19)), heute))
        // 13.12.2026 ist ein Sonntag
        assertEquals("So 14:05", KalenderLogik.zeitText(termin(2, um(14, 5, heute.plusDays(1)), um(15, tag = heute.plusDays(1))), heute))
        assertEquals("ganztags", KalenderLogik.zeitText(termin(3, um(0), um(0), ganztags = true), heute))
    }

    @Test
    fun grussNachTageszeit() {
        assertEquals("Guten Morgen", KalenderLogik.gruss(LocalTime.of(7, 0)))
        assertEquals("Guten Tag", KalenderLogik.gruss(LocalTime.of(13, 0)))
        assertEquals("Guten Abend", KalenderLogik.gruss(LocalTime.of(19, 0)))
    }

    @Test
    fun ganztagsAusUtcBehaeltDasDatum() {
        // 12.12.2026 00:00 UTC
        val millis = 1797033600000L
        val z = KalenderLogik.zeitpunkt(millis, ganztags = true, zone = ZoneId.of("America/New_York"))
        assertEquals(heute, z.toLocalDate())
    }
}
