package at.lukas.sbhome.todo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class SortierLogikTest {
    private val heute = LocalDate.of(2026, 12, 19)
    private fun a(id: String, titel: String, tagErstellt: Int, faellig: LocalDate? = null, erledigt: Boolean = false, liste: String = "l") =
        Aufgabe(id = id, liste = liste, titel = titel, faellig = faellig, erledigt = erledigt,
            erstelltAm = Instant.parse("2026-12-01T10:00:00Z").plusSeconds(tagErstellt * 86_400L))

    private val aufgaben = listOf(
        a("t1", "Stromrechnung überweisen", 0),
        a("t2", "brot ansetzen", 11, faellig = heute.plusDays(2)),
        a("t3", "Äpfel kaufen", 2),
        a("t4", "Zahnarzt anrufen", 15),
        a("t5", "Steuerausgleich", 7, faellig = heute),
        a("t6", "Erledigtes", 16, erledigt = true),
        a("x", "Andere Liste", 3, liste = "m"),
    )
    private fun ids(art: Sortierung, meinTag: List<MeinTagEintrag> = emptyList()) =
        SortierLogik.offen(aufgaben, "l", art, meinTag, heute).map { it.id }

    @Test
    fun faelligkeitIstStandard() {
        assertEquals(Sortierung.Faelligkeit, Sortierung.aus(null))
        assertEquals(Sortierung.Alphabetisch, Sortierung.aus("Alphabetisch"))
        assertEquals(Sortierung.Faelligkeit, Sortierung.aus("Unbekannt"))
        assertEquals(listOf("t5", "t2", "t1", "t3", "t4"), ids(Sortierung.Faelligkeit))
    }

    @Test
    fun erstelltNeuesteZuerst() = assertEquals(listOf("t4", "t2", "t5", "t3", "t1"), ids(Sortierung.Erstellt))

    @Test
    fun alphabetischDeutschOhneGrossKlein() = assertEquals(listOf("t3", "t2", "t5", "t1", "t4"), ids(Sortierung.Alphabetisch))

    @Test
    fun meinTagZuerstInReihenfolgeDesHinzufuegens() {
        val zeit = Instant.parse("2026-12-19T07:00:00Z")
        val mt = listOf(
            MeinTagEintrag("e1", "t1", heute, zeit.plusSeconds(600)),
            MeinTagEintrag("e2", "t3", heute, zeit),
            MeinTagEintrag("e3", "t4", heute.minusDays(1), zeit), // gestern zählt nicht
        )
        assertEquals(listOf("t3", "t1", "t4", "t2", "t5"), ids(Sortierung.MeinTag, mt))
    }

    @Test
    fun verschiebenUndZiele() {
        val eigen = Liste("l", "Aufgaben", "ich", geteilt = false, reihenfolge = 0)
        val haushalt = Liste("h", "Haushalt", "ich", geteilt = true, reihenfolge = 1)
        val arbeit = Liste("m", "Arbeit", "ich", geteilt = false, reihenfolge = 2)
        assertEquals(listOf("m", "h"), SortierLogik.ziele(listOf(haushalt, arbeit, eigen), "l").map { it.id })

        val geteilt = aufgaben[0].copy(liste = "h", zustaendig = "Juliane")
        assertNull(SortierLogik.verschieben(geteilt, arbeit).zustaendig)
        assertEquals("m", SortierLogik.verschieben(geteilt, arbeit).liste)
        assertEquals("Juliane", SortierLogik.verschieben(geteilt, haushalt.copy(id = "h2")).zustaendig)
    }
}
