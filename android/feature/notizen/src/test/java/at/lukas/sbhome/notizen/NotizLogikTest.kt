package at.lukas.sbhome.notizen

import at.lukas.sbhome.core.daten.Profil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

class NotizLogikTest {
    private val jetzt = Instant.parse("2026-12-23T12:00:00Z")
    private val wien = ZoneId.of("Europe/Vienna")
    private fun vor(tage: Long) = jetzt.minus(tage, ChronoUnit.DAYS)
    private fun in_(tage: Long) = jetzt.plus(tage, ChronoUnit.DAYS)

    @Test
    fun merkerLiegtNachAblaufImArchiv() {
        val n = NotizLogik.merker(Notiz("a"), true, jetzt)
        assertEquals(Ort.Uebersicht, NotizLogik.ort(n, in_(6)))
        assertEquals(Ort.Archiv, NotizLogik.ort(n, in_(7)))
        // Aus dem Archiv geholt, bleibt sie
        assertEquals(Ort.Uebersicht, NotizLogik.ort(NotizLogik.hervorholen(n), in_(8)))
    }

    @Test
    fun anheftenUndNachschlagenBeendenDenMerker() {
        val n = NotizLogik.merker(Notiz("a"), true, jetzt)
        assertNull(NotizLogik.anheften(n, true).merkerBis)
        assertNull(NotizLogik.nachschlagen(n, true).merkerBis)
        assertEquals(n.merkerBis, NotizLogik.anheften(n, false).merkerBis)
        assertEquals(false, NotizLogik.merker(Notiz("b", nachschlagen = true), true, jetzt).nachschlagen)
    }

    @Test
    fun uebersichtTrenntNachschlagenUndSortiert() {
        val alle = listOf(
            Notiz("alt", geaendertAm = vor(5)),
            Notiz("neu", geaendertAm = vor(1)),
            Notiz("fest", geaendertAm = vor(9), angeheftet = true),
            Notiz("merker2", merkerBis = in_(5)),
            Notiz("merker1", merkerBis = in_(2)),
            Notiz("abgelaufen", merkerBis = vor(1)),
            Notiz("masse", nachschlagen = true),
            Notiz("archiv", archiviertAm = vor(1)),
            Notiz("weg", geloeschtAm = vor(1)),
        )
        assertEquals(listOf("merker1", "merker2", "fest", "neu", "alt"), NotizLogik.uebersicht(alle, false, jetzt).map { it.id })
        assertEquals(listOf("masse"), NotizLogik.uebersicht(alle, true, jetzt).map { it.id })
        assertEquals(setOf("abgelaufen", "archiv"), NotizLogik.archiv(alle, jetzt).map { it.id }.toSet())
    }

    @Test
    fun papierkorbZeigtNurEigene() {
        val alle = listOf(Notiz("a", besitzer = "ich", geloeschtAm = jetzt), Notiz("b", besitzer = "du", geteilt = true, geloeschtAm = jetzt), Notiz("c", geloeschtAm = jetzt))
        assertEquals(setOf("a", "c"), NotizLogik.papierkorb(alle, "ich", jetzt).map { it.id }.toSet())
    }

    @Test
    fun texteZuZeiten() {
        assertEquals("noch 7 Tage", NotizLogik.merkerText(in_(7), jetzt, wien))
        assertEquals("noch bis morgen", NotizLogik.merkerText(in_(1), jetzt, wien))
        assertEquals("noch heute", NotizLogik.merkerText(jetzt.plusSeconds(60), jetzt, wien))
        assertEquals("verschwindet in 30 Tagen", NotizLogik.papierkorbText(jetzt, jetzt))
        assertEquals("verschwindet morgen", NotizLogik.papierkorbText(vor(29), jetzt))
        assertEquals("13:00", NotizLogik.datumText(jetzt, jetzt, wien))
        assertEquals("gestern", NotizLogik.datumText(vor(1), jetzt, wien))
        assertEquals("", NotizLogik.datumText(Instant.EPOCH, jetzt, wien))
    }

    @Test
    fun titelUndVorschauOhneMarkdown() {
        val n = Notiz("a", text = "## Einkauf\n\n- [ ] **Milch**\n- [x] ~~Brot~~\n\n&nbsp;\n\n[Seite](https://a.at/b) und <u>mehr</u>")
        assertEquals("Einkauf", NotizLogik.anzeigeTitel(n))
        assertEquals("Milch · Brot · Seite und mehr", NotizLogik.vorschau(n))
        assertEquals("1 von 2", NotizLogik.hakenStand(n.text))
        assertNull(NotizLogik.hakenStand("nur Text"))
        assertEquals("Leere Notiz", NotizLogik.anzeigeTitel(Notiz("b")))
    }

    @Test
    fun zeilenLesenTabellenUndSonderzeichen() {
        assertEquals(
            listOf("Marke, Größe", "Boss, 33/32"),
            NotizLogik.zeilen("| Marke | Größe |\n| ----- | :---: |\n| **Boss** | 33/32 |\n\n---"),
        )
        assertEquals(listOf("snake_case a*b x & <"), NotizLogik.zeilen("snake\\_case a\\*b x &amp; &lt;"))
        assertEquals(listOf("C++ und D++, 2 * 3 * 4"), NotizLogik.zeilen("C++ und D++, 2 * 3 * 4"))
        assertEquals(listOf("alles auf einmal"), NotizLogik.zeilen("++***alles** auf* einmal++"))
        assertEquals(listOf("erledigt"), NotizLogik.zeilen("  1. [x] erledigt"))
    }

    @Test
    fun eigenerTextBleibtWennDieNotizAmServerVerschwindet() {
        val n = Notiz("a", besitzer = "du", titel = "Plan", text = "x", geteilt = true, fassung = 4)
        assertEquals(true, NotizLogik.aufheben(n, textGeaendert = true))
        assertEquals(false, NotizLogik.aufheben(n, textGeaendert = false))
        assertEquals(false, NotizLogik.aufheben(n.copy(geloeschtAm = jetzt), textGeaendert = true))
        val k = NotizLogik.andereFassung(n, "b")
        assertEquals("Plan (andere Fassung)", k.titel)
        assertEquals(false, k.geteilt)
        assertEquals("b", k.id)
    }

    @Test
    fun teilTextNenntDieAnderePerson() {
        val n = Notiz("a", besitzer = "ich")
        assertNull(NotizLogik.teilText(n, "ich", Profil.Lukas))
        assertEquals("Geteilt mit Juliane", NotizLogik.teilText(n.copy(geteilt = true), "ich", Profil.Lukas))
        assertEquals("Von Lukas", NotizLogik.teilText(n.copy(geteilt = true, besitzer = "du"), "ich", Profil.Juliane))
        // Vor dem ersten Abgleich kennt das Handy sein Konto noch nicht
        assertNull(NotizLogik.teilText(Notiz("b"), null, Profil.Lukas))
    }

    @Test
    fun geteiltesUndZuletztNotiert() {
        val alle = listOf(
            Notiz("1", geteilt = true, geaendertAm = vor(3)),
            Notiz("2", geteilt = true, nachschlagen = true, geaendertAm = vor(2)),
            Notiz("3", geaendertAm = vor(1)),
            Notiz("4", geteilt = true, geaendertAm = jetzt, archiviertAm = jetzt),
        )
        assertEquals(listOf("1", "2"), NotizLogik.geteilt(alle, jetzt).map { it.id })
        assertEquals("3", NotizLogik.zuletzt(alle, jetzt)?.id)
        assertEquals(null, NotizLogik.zuletzt(emptyList(), jetzt))
    }
}
