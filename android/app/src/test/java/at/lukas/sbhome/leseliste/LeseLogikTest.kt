package at.lukas.sbhome.leseliste

import org.junit.Assert.assertEquals
import org.junit.Test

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
    fun tokenLesen() {
        assertEquals("xyz", LeseLogik.tokenLesen("""{"token":"xyz","record":{"id":"1"}}"""))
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
