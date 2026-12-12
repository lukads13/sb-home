package at.lukas.sbhome.leseliste

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

class LeseLogikTest {
    private fun e(id: String, status: String = "Neu", kategorie: String = "Kochen & Brot", gespeichert: String = "2020-01-01 00:00:00.000Z") =
        Eintrag(id = id, url = "https://beispiel.at/$id", titel = "T$id", seite = "beispiel.at", status = status, kategorie = kategorie, gespeichert = gespeichert)

    @Test
    fun seiteAusPocketBaseLesen() {
        val text = """{"page":1,"perPage":500,"totalItems":1,"totalPages":1,"items":[
            {"id":"abc","url":"https://de.wikipedia.org/wiki/Kynismus","titel":"Kynismus – Wikipedia","seite":"de.wikipedia.org",
             "art":"Artikel","kategorie":"Arbeit & Karriere","status":"Weiterverwenden","wiedervorlage":"","gespeichert":"2020-03-27 00:00:00.000Z","extra":1}]}"""
        val seite = LeseLogik.seiteLesen(text)
        assertEquals(1, seite.totalPages)
        assertEquals("Weiterverwenden", seite.items.single().status)
        assertEquals("27.03.2020", LeseLogik.datumText(seite.items.single().gespeichert))
    }

    @Test
    fun anmeldungLesen() {
        val a = LeseLogik.anmeldungLesen("""{"token":"xyz","record":{"id":"u1","email":"lukas@heimserver.lan"}}""")
        assertEquals("xyz", a.token)
        assertEquals("u1", a.record.id)
    }

    @Test
    fun neueIdPasstZuPocketBase() {
        val id = LeseLogik.neueId(Random(1))
        assertEquals(15, id.length)
        assertTrue(id.all { it in 'a'..'z' || it in '0'..'9' })
    }

    @Test
    fun faelligeWiedervorlagen() {
        val heute = LocalDate.of(2026, 12, 13)
        val liste = listOf(
            e("1", status = "Wiedervorlage").copy(wiedervorlage = "2026-12-13 00:00:00.000Z"),
            e("2", status = "Wiedervorlage").copy(wiedervorlage = "2026-12-01 00:00:00.000Z"),
            e("3", status = "Wiedervorlage").copy(wiedervorlage = "2026-12-14 00:00:00.000Z"),
            e("4", status = "Wiedervorlage"),
            e("5", status = "Neu").copy(wiedervorlage = "2026-12-01 00:00:00.000Z"),
        )
        assertEquals(listOf("1", "2"), LeseLogik.faellig(liste, heute).map { it.id })
        assertEquals("2026-12-20 00:00:00.000Z", LeseLogik.pbDatum(LeseLogik.wiedervorlageAm(heute, Wann.Woche)))
    }

    @Test
    fun zusammenfuehrenLaesstWartendeAenderungenStehen() {
        val lokal = listOf(
            e("a", status = "Gelesen").copy(offen = true), // am Handy geändert, noch nicht gesendet
            e("b"), // unverändert
            e("c").copy(neu = true), // am Handy neu
            e("d"), // am Server gelöscht
        )
        val server = listOf(e("a"), e("b", status = "Weiterverwenden"), e("x"))
        val z = LeseLogik.eintraegeZusammenfuehren(lokal, server)
        assertEquals(listOf("b", "x"), z.speichern.map { it.id })
        assertEquals(listOf("d"), z.loeschen)
    }

    @Test
    fun linkAusGeteiltemText() {
        assertEquals("https://www.chefkoch.de/rezepte/123", LeseLogik.urlAusText("Schau mal: https://www.chefkoch.de/rezepte/123."))
        assertEquals(null, LeseLogik.urlAusText("kein Link"))
        assertEquals("chefkoch.de", LeseLogik.seiteAusUrl("https://www.chefkoch.de/rezepte/123"))
        assertTrue(LeseLogik.istVideo("https://youtu.be/abc"))
        assertEquals("Kochen & Brot", LeseLogik.kategorieVorschlag("https://www.chefkoch.de/rezepte/123", ""))
        assertEquals(null, LeseLogik.kategorieVorschlag("https://example.org", "Irgendwas"))
    }

    @Test
    fun notizAlsMarkdown() {
        val md = LeseLogik.alsMarkdown(e("1"), Notiz(id = "n", eintrag = "1", zitate = listOf("Erste Stelle"), gedanke = "Ausprobieren"))
        assertEquals("## T1\n\nhttps://beispiel.at/1\n\n> Erste Stelle\n\nAusprobieren\n", md)
    }

    @Test
    fun absaetzeHinUndZurueck() {
        val a = listOf(Absatz("ueberschrift", "Titel"), Absatz("text", "Hallo"))
        assertEquals(a, LeseLogik.absaetzeLesen(LeseLogik.absaetzeText(a)))
        assertEquals(emptyList<String>(), LeseLogik.zitateLesen(""))
    }

    @Test
    fun filternNachStatusUndKategorieNeuesteZuerst() {
        val liste = listOf(
            e("1", gespeichert = "2021-01-01 00:00:00.000Z"),
            e("2", gespeichert = "2024-01-01 00:00:00.000Z"),
            e("3", status = "Gelesen"),
            e("4", kategorie = "Reisen & Draußen"),
        )
        assertEquals(listOf("2", "1", "4"), LeseLogik.filtern(liste, Status.Neu, null).map { it.id })
        assertEquals(listOf("2", "1"), LeseLogik.filtern(liste, Status.Neu, "Kochen & Brot").map { it.id })
        assertEquals(listOf("3"), LeseLogik.filtern(liste, Status.Gelesen, null).map { it.id })
    }

    @Test
    fun anzahlJeStatus() {
        val liste = listOf(e("1"), e("2"), e("3", status = "Gelesen"), e("4", kategorie = "Reisen & Draußen"))
        val alle = LeseLogik.anzahlJeStatus(liste, null)
        assertEquals(3, alle[Status.Neu])
        assertEquals(1, alle[Status.Gelesen])
        assertEquals(0, alle[Status.Wiedervorlage])
        assertEquals(2, LeseLogik.anzahlJeStatus(liste, "Kochen & Brot")[Status.Neu])
    }

    @Test
    fun titelUndUnterzeile() {
        assertEquals("T1", LeseLogik.anzeigeTitel(e("1")))
        assertEquals("beispiel.at", LeseLogik.anzeigeTitel(e("1").copy(titel = "")))
        assertEquals("https://x.at", LeseLogik.anzeigeTitel(Eintrag(id = "x", url = "https://x.at")))
        assertEquals("beispiel.at, gespeichert 01.01.2020", LeseLogik.unterzeile(e("1")))
        assertEquals("", LeseLogik.unterzeile(Eintrag(id = "x", url = "u")))
        assertEquals("", LeseLogik.datumText("kaputt"))
    }

    @Test
    fun mitStatusAendertNurDenEinen() {
        val neu = LeseLogik.mitStatus(listOf(e("1"), e("2")), "2", Status.Wiedervorlage)
        assertEquals(listOf("Neu", "Wiedervorlage"), neu.map { it.status })
    }
}
