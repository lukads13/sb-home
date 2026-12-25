package at.lukas.sbhome.kalender

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class KalenderRasterTest {
    private val zone = ZoneId.of("Europe/Vienna")
    private val do17 = LocalDate.of(2026, 12, 17)

    private fun um(h: Int, m: Int = 0, tag: LocalDate = do17) = ZonedDateTime.of(tag, LocalTime.of(h, m), zone)
    private fun t(id: Long, von: ZonedDateTime, bis: ZonedDateTime, ganz: Boolean = false) = Termin(id, "T$id", von, bis, ganz, "K")

    @Test
    fun wocheBeginntMontagOderSonntag() {
        assertEquals(LocalDate.of(2026, 12, 14), KalenderRaster.wochenStart(do17))
        assertEquals(LocalDate.of(2026, 12, 13), KalenderRaster.wochenStart(do17, DayOfWeek.SUNDAY))
        assertEquals(7, KalenderRaster.tage(Ansicht.Woche, do17).size)
        assertEquals(14, KalenderRaster.tage(Ansicht.ZweiWochen, do17).size)
        assertEquals(listOf(do17), KalenderRaster.tage(Ansicht.Tag, do17))
    }

    @Test
    fun monatsrasterHatVolleWochen() {
        val tage = KalenderRaster.monatsTage(do17)
        assertEquals(LocalDate.of(2026, 11, 30), tage.first())
        assertEquals(LocalDate.of(2027, 1, 3), tage.last())
        assertEquals(35, tage.size)
        // Februar 2027 beginnt am Montag und hat genau vier Wochen
        assertEquals(28, KalenderRaster.monatsTage(LocalDate.of(2027, 2, 10)).size)
    }

    @Test
    fun blaetternJeAnsicht() {
        assertEquals(LocalDate.of(2026, 12, 18), KalenderRaster.weiter(Ansicht.Tag, do17, 1))
        assertEquals(LocalDate.of(2026, 12, 10), KalenderRaster.weiter(Ansicht.Woche, do17, -1))
        assertEquals(LocalDate.of(2026, 12, 31), KalenderRaster.weiter(Ansicht.ZweiWochen, do17, 1))
        assertEquals(LocalDate.of(2027, 2, 28), KalenderRaster.weiter(Ansicht.Monat, LocalDate.of(2027, 1, 31), 1))
    }

    @Test
    fun titel() {
        assertEquals("Donnerstag, 17. Dezember", KalenderRaster.titel(Ansicht.Tag, do17))
        assertEquals("KW 51 · 14. bis 20. Dez", KalenderRaster.titel(Ansicht.Woche, do17))
        assertEquals("14. bis 27. Dez", KalenderRaster.titel(Ansicht.ZweiWochen, do17))
        assertEquals("Dezember 2026", KalenderRaster.titel(Ansicht.Monat, do17))
        assertEquals("KW 53 · 28. Dez bis 3. Jän", KalenderRaster.titel(Ansicht.Woche, LocalDate.of(2026, 12, 30)))
    }

    @Test
    fun terminAmTag() {
        val abends = t(1, um(23), um(1, tag = do17.plusDays(1)))
        assertTrue(KalenderRaster.amTag(abends, do17))
        assertTrue(KalenderRaster.amTag(abends, do17.plusDays(1)))
        val bisMitternacht = t(2, um(22), do17.plusDays(1).atStartOfDay(zone))
        assertFalse(KalenderRaster.amTag(bisMitternacht, do17.plusDays(1)))
        val ganz = t(3, do17.atStartOfDay(zone), do17.plusDays(1).atStartOfDay(zone), ganz = true)
        assertTrue(KalenderRaster.amTag(ganz, do17))
        assertFalse(KalenderRaster.amTag(ganz, do17.plusDays(1)))
        assertEquals(listOf(3L, 2L), KalenderRaster.termineAm(listOf(bisMitternacht, ganz), do17).map { it.id })
    }

    @Test
    fun ueberschneidungenNebeneinander() {
        val p = KalenderRaster.platzieren(
            listOf(t(1, um(8), um(12)), t(2, um(9), um(10)), t(3, um(11), um(13)), t(4, um(14), um(15))),
            do17,
        ).associateBy { it.termin.id }
        assertEquals(0, p.getValue(1).spalte)
        assertEquals(1, p.getValue(2).spalte)
        assertEquals(1, p.getValue(3).spalte) // Spalte von 2 ist um 11 wieder frei
        assertEquals(2, p.getValue(1).spalten)
        assertEquals(1, p.getValue(4).spalten)
        assertEquals(8f / 24, p.getValue(1).von, 0.001f)
    }

    @Test
    fun kurzeTermineWerdenGestreckt() {
        val p = KalenderRaster.platzieren(listOf(t(1, um(9), um(9, 5))), do17).single()
        assertEquals(20f / (24 * 60), p.bis - p.von, 0.0001f)
    }

    @Test
    fun belegteStundenOhneDoppelzaehlung() {
        val liste = listOf(t(1, um(8), um(12)), t(2, um(11), um(13)), t(3, um(18), um(19, 30)))
        assertEquals(6.5f, KalenderRaster.belegteStunden(liste, do17), 0.01f)
    }

    @Test
    fun zeitspanne() {
        assertEquals("18:00 bis 19:30", KalenderRaster.zeitspanne(t(1, um(18), um(19, 30))))
        assertEquals("23:00 bis Fr 01:00", KalenderRaster.zeitspanne(t(1, um(23), um(1, tag = do17.plusDays(1)))))
        assertEquals("ganztags", KalenderRaster.zeitspanne(t(1, do17.atStartOfDay(zone), do17.plusDays(1).atStartOfDay(zone), true)))
        assertEquals("ganztags bis Sa 19. Dez", KalenderRaster.zeitspanne(t(1, do17.atStartOfDay(zone), do17.plusDays(3).atStartOfDay(zone), true)))
    }

    @Test
    fun erinnerungText() {
        assertEquals("Zum Beginn", KalenderRaster.erinnerungText(0))
        assertEquals("30 Minuten vorher", KalenderRaster.erinnerungText(30))
        assertEquals("1 Stunde vorher", KalenderRaster.erinnerungText(60))
        assertEquals("2 Stunden vorher", KalenderRaster.erinnerungText(120))
        assertEquals("1 Tag vorher", KalenderRaster.erinnerungText(1440))
        assertEquals("90 Minuten vorher", KalenderRaster.erinnerungText(90))
    }

    @Test
    fun sprungziele() {
        val t = t(7, um(18), um(19))
        val a = KalenderZiel.termin(KalenderZiel.termin(t))!!
        assertEquals(7L, a.id)
        assertEquals(t.beginn.toInstant().toEpochMilli(), a.beginnMs)
        assertEquals(null, KalenderZiel.termin("termin/x/1/2"))
        assertEquals(do17, KalenderZiel.tag(KalenderZiel.tag(do17)))
        assertEquals(null, KalenderZiel.tag("liste"))
    }

    @Test
    fun tagInfoFuerDieSchnellansicht() {
        val ganz = t(1, do17.atStartOfDay(zone), do17.plusDays(1).atStartOfDay(zone), true).copy(titel = "4. Advent")
        val liste = listOf(ganz, t(2, um(8), um(12)), t(3, um(18), um(19, 30)))
        assertEquals("4. Advent · 2 Termine, 5,5 h belegt", KalenderRaster.tagInfo(liste, do17))
        assertEquals("frei", KalenderRaster.tagInfo(liste, do17.plusDays(1)))
        assertEquals("1 Termin, 4 h belegt", KalenderRaster.tagInfo(liste.subList(1, 2), do17))
    }

    @Test
    fun tagesblattTeiltAmJetzt() {
        val liste = listOf(t(1, um(8), um(12)), t(2, um(14), um(16)), t(3, do17.atStartOfDay(zone), do17.plusDays(1).atStartOfDay(zone), true), t(4, um(18), um(19)))
        val b = KalenderRaster.tagesblatt(liste, um(15))
        assertEquals(listOf(3L), b.ganztags.map { it.id })
        assertEquals(listOf(1L), b.vorbei.map { it.id })
        assertEquals(listOf(2L, 4L), b.kommt.map { it.id })
    }

    @Test
    fun alsNaechstesAbJetztMitMorgen() {
        val morgen = do17.plusDays(1)
        val liste = listOf(
            t(1, um(8), um(12)),
            t(2, um(14), um(16)),
            t(3, um(18), um(19)),
            t(4, do17.atStartOfDay(zone), morgen.atStartOfDay(zone), true),
            t(5, um(9, tag = morgen), um(10, tag = morgen)),
            t(6, um(9, tag = morgen.plusDays(1)), um(10, tag = morgen.plusDays(1))),
        )
        val (heute, folgetag) = KalenderRaster.alsNaechstesAb(liste, um(15))
        assertEquals(do17, heute.first)
        assertEquals(listOf(4L, 2L, 3L), heute.second.map { it.id })
        assertEquals(morgen, folgetag.first)
        assertEquals(listOf(5L), folgetag.second.map { it.id })
    }

    @Test
    fun todoTextNurBeiOffenen() {
        assertEquals(null, KalenderRaster.todoText(0))
        assertEquals("1 To-do", KalenderRaster.todoText(1))
        assertEquals("3 To-dos", KalenderRaster.todoText(3))
    }
}
