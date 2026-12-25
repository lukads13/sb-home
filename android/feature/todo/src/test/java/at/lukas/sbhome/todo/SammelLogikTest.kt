package at.lukas.sbhome.todo

import at.lukas.sbhome.todo.SammelLogik.Grund
import at.lukas.sbhome.todo.SammelLogik.Zeitraum
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class SammelLogikTest {
    private val heute = LocalDate.of(2026, 12, 18)
    private fun a(id: String, faellig: LocalDate? = null, erledigt: Boolean = false, wichtig: Boolean = false, zustaendig: String? = null, liste: String = "l1") =
        Aufgabe(id = id, liste = liste, titel = "Aufgabe $id", faellig = faellig, erledigt = erledigt, wichtig = wichtig, zustaendig = zustaendig,
            erstelltAm = Instant.parse("2026-12-01T10:00:00Z"))
    private fun e(id: String, aufgabe: String, tag: LocalDate, minute: Int = 0) =
        MeinTagEintrag(id, aufgabe, tag, Instant.parse("2026-12-18T08:00:00Z").plusSeconds(minute * 60L))

    @Test
    fun meinTagNurHeuteInReihenfolgeDesHinzufuegens() {
        val aufgaben = listOf(a("x"), a("y", erledigt = true), a("z"))
        val eintraege = listOf(
            e("1", "z", heute, 5), e("2", "x", heute, 1), e("3", "y", heute, 3),
            e("4", "z", heute.minusDays(1)), e("5", "weg", heute),
        )
        assertEquals(listOf("x", "y", "z"), SammelLogik.meinTag(eintraege, aufgaben, heute).map { it.aufgabe.id })
        // am nächsten Tag ist Mein Tag leer
        assertEquals(emptyList<Any>(), SammelLogik.meinTag(eintraege, aufgaben, heute.plusDays(1)))
        assertEquals("2", SammelLogik.eintragHeute(eintraege, "x", heute)?.id)
        assertNull(SammelLogik.eintragHeute(eintraege, "x", heute.plusDays(1)))
    }

    @Test
    fun vorschlaegeJeAufgabeEinmalUndOhneSchonDrin() {
        val aufgaben = listOf(
            a("alt", faellig = heute.minusDays(2), zustaendig = "Lukas"),
            a("heute", faellig = heute),
            a("mir", zustaendig = "Lukas"),
            a("ihr", zustaendig = "Juliane"),
            a("gestern"),
            a("drin", faellig = heute),
            a("fertig", faellig = heute.minusDays(1), erledigt = true),
        )
        val eintraege = listOf(e("1", "gestern", heute.minusDays(1)), e("2", "drin", heute))
        val v = SammelLogik.vorschlaege(eintraege, aufgaben, heute, "Lukas")
        assertEquals(
            listOf("alt" to Grund.Ueberfaellig, "heute" to Grund.HeuteFaellig, "mir" to Grund.Zugewiesen, "gestern" to Grund.VonGestern),
            v.map { it.aufgabe.id to it.grund },
        )
    }

    @Test
    fun wichtigUndGeplant() {
        val listen = listOf(Liste("l1", "Zuhause", "u", false), Liste("l2", "Arbeit", "u", false))
        val aufgaben = listOf(
            a("w1", wichtig = true, liste = "l1"), a("w2", wichtig = true, liste = "l2"), a("w3", wichtig = true, erledigt = true),
            a("p1", faellig = heute.plusDays(5)), a("p2", faellig = heute.minusDays(1)), a("p3", faellig = heute), a("p4", faellig = heute.plusDays(1)),
        )
        assertEquals(listOf("w2", "w1"), SammelLogik.wichtig(aufgaben, listen).map { it.id })
        val g = SammelLogik.geplant(aufgaben, heute)
        assertEquals(listOf(Zeitraum.Ueberfaellig, Zeitraum.Heute, Zeitraum.Morgen, Zeitraum.Spaeter), g.map { it.first })
        assertEquals(listOf("p2", "p3", "p4", "p1"), g.flatMap { it.second }.map { it.id })
    }

    @Test
    fun heuteKopf() {
        val zeilen = listOf(
            SammelLogik.MeinTagZeile(a("x", erledigt = true), e("1", "x", heute)),
            SammelLogik.MeinTagZeile(a("y"), e("2", "y", heute)),
        )
        val alt = SammelLogik.Vorschlag(a("s").copy(titel = "Strom zahlen"), Grund.Ueberfaellig)
        assertEquals(SammelLogik.HeuteKopf("Wann es passt", "1 von 2", "„Strom zahlen“ ist überfällig"), SammelLogik.heuteKopf(zeilen, listOf(alt)))
        assertEquals("", SammelLogik.heuteKopf(zeilen, emptyList())?.hinweis)
        assertEquals("Passt heute etwas davon?", SammelLogik.heuteKopf(emptyList(), List(3) { SammelLogik.Vorschlag(a("v$it"), Grund.Zugewiesen) })?.titel)
        assertNull(SammelLogik.heuteKopf(emptyList(), emptyList()))
    }

    @Test
    fun meinTagJson() {
        val e = MeinTagEintrag("abc", "auf", heute, Instant.parse("2026-12-18T08:00:00Z"), "u1")
        assertEquals(e, TodoJson.meinTag(TodoJson.mitId(e.id, TodoJson.felder(e))))
    }

    @Test
    fun tagBeimAnlegen() {
        val tag = LocalDate.of(2026, 12, 25)
        assertEquals(null, Wann.Heute.faellig(tag))
        assertEquals(null, Wann.Offen.faellig(tag))
        assertEquals(LocalDate.of(2026, 12, 26), Wann.Morgen.faellig(tag))
        assertEquals(LocalDate.of(2027, 1, 1), Wann.Woche.faellig(tag))
    }

    @Test
    fun neuSchlaegtOffeneOderErsteEigeneListeVor() {
        val geteilt = Liste("g", "Einkauf", "x", true)
        val eigene = Liste("m", "Haushalt", "x", false)
        assertEquals("g", SammelLogik.vorgeschlageneListe(listOf(geteilt, eigene), "g")?.id)
        assertEquals("m", SammelLogik.vorgeschlageneListe(listOf(geteilt, eigene), "@mein_tag")?.id)
        assertEquals("g", SammelLogik.vorgeschlageneListe(listOf(geteilt), null)?.id)
        assertEquals(null, SammelLogik.vorgeschlageneListe(emptyList(), null))
    }

    @Test
    fun irgendwannOhneDatumOhneMeinTagWichtigesZuerst() {
        val alle = listOf(a("1"), a("2", wichtig = true), a("3", faellig = heute), a("4", erledigt = true), a("5"))
        assertEquals(listOf("2", "1"), SammelLogik.irgendwann(alle, listOf(e("m", "5", heute), e("n", "1", heute.minusDays(1))), heute).map { it.id })
    }
}
