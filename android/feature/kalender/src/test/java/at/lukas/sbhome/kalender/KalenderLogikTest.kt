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
    fun standSagtWasDerTagNochLaesst() {
        val frueh = termin(1, um(9), um(10))
        val abend = termin(2, um(18), um(19))
        val ganz = termin(3, um(0), um(0, tag = heute.plusDays(1)), ganztags = true)
        assertEquals("Frei bis 18:00" to "noch 4 Stunden", KalenderLogik.stand(listOf(abend, frueh, ganz), um(14, 10)))
        assertEquals("Frei bis 18:00" to "noch 1 Minute", KalenderLogik.stand(listOf(abend), um(17, 59)))
        assertEquals("T2" to "bis 19:00", KalenderLogik.stand(listOf(abend, frueh), um(18, 30)))
        assertEquals("Ab jetzt frei" to "keine Termine mehr", KalenderLogik.stand(listOf(frueh), um(12)))
        assertEquals("Heute frei" to "keine Termine", KalenderLogik.stand(listOf(ganz), um(12)))
        // Gestern Abend bis Mitternacht zählt heute nicht mehr.
        val gestern = termin(4, um(22, tag = heute.minusDays(1)), um(0))
        assertEquals("Heute frei" to "keine Termine", KalenderLogik.stand(listOf(gestern), um(12)))
    }

    @Test
    fun naechsterTerminUndWann() {
        val jetzt = um(12)
        val laeuft = termin(1, um(11), um(13))
        val spaeter = termin(2, um(14, 30), um(15))
        val morgen = termin(3, um(9, tag = heute.plusDays(1)), um(10, tag = heute.plusDays(1)))
        val ganz = termin(4, um(0, tag = heute.plusDays(1)), um(0, tag = heute.plusDays(2)), ganztags = true)
        assertEquals(2L, KalenderLogik.naechster(listOf(morgen, ganz, laeuft, spaeter), jetzt)?.id)
        assertEquals(3L, KalenderLogik.naechster(listOf(ganz, laeuft, morgen), jetzt)?.id)
        assertEquals(null, KalenderLogik.naechster(listOf(laeuft, ganz), jetzt))
        assertEquals("in 3 Stunden", KalenderLogik.wannText(spaeter, jetzt))
        assertEquals("in 20 Minuten", KalenderLogik.wannText(spaeter, um(14, 10)))
        assertEquals("morgen, 09:00", KalenderLogik.wannText(morgen, jetzt))
    }

    @Test
    fun terminAnDerPinnwandGiltAufBeidenHandys() {
        val t = termin(7, um(9), um(10))
        val d = TerminDetails(t, "", wiederkehrend = false, erinnerungen = emptyList(), schreibbar = true, syncId = "abc@google")
        assertEquals("s:abc@google", TerminPin.schluessel(d))
        assertEquals("abc@google", TerminPin.syncId("s:abc@google"))
        // Ohne Kennung zählt am anderen Handy derselbe Titel mit, nicht nur dieselbe Id
        val lokal = TerminPin.schluessel(d.copy(syncId = null))
        assertEquals(null, TerminPin.syncId(lokal))
        assertEquals(true, TerminPin.passt(lokal, t))
        assertEquals(false, TerminPin.passt(lokal, t.copy(titel = "Anderer")))
    }
}
