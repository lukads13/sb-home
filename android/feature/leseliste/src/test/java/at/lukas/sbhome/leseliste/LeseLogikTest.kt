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
    fun felderFuerDieWarteschlange() {
        val neu = e("a").copy(neu = true, titelVorlaeufig = true, art = "")
        val f = LeseLogik.eintragFelder(neu, "besitzer1")
        assertEquals("\"\"", f["titel"].toString())
        assertEquals("\"Artikel\"", f["art"].toString())
        assertEquals("\"besitzer1\"", f["besitzer"].toString())
        assertEquals("\"https://beispiel.at/a\"", f["url"].toString())

        val geaendert = LeseLogik.eintragFelder(e("b", status = "Gelesen"), "besitzer1")
        assertEquals("\"Tb\"", geaendert["titel"].toString())
        assertEquals("\"Gelesen\"", geaendert["status"].toString())
        assertEquals(null, geaendert["besitzer"])
        assertEquals(null, geaendert["url"])

        val n = LeseLogik.notizFelder(Notiz(id = "n", eintrag = "a", zitate = listOf("x"), gedanke = "g", neu = true), "besitzer1")
        assertEquals("[\"x\"]", n["zitate"].toString())
        assertEquals("\"a\"", n["eintrag"].toString())
        assertEquals(null, LeseLogik.notizFelder(Notiz(id = "n", eintrag = "a"), "b")["eintrag"])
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

    @Test
    fun sortierungNachDatumUndAlphabet() {
        val liste = listOf(
            Eintrag(id = "1", url = "https://a.at/1", titel = "Brot backen", status = "Neu", gespeichert = "2026-12-01 10:00:00.000Z"),
            Eintrag(id = "2", url = "https://a.at/2", titel = "Äpfel lagern", status = "Neu", gespeichert = "2026-12-03 10:00:00.000Z"),
            Eintrag(id = "3", url = "https://a.at/3", titel = "zelten", status = "Neu", gespeichert = "2026-12-02 10:00:00.000Z"),
        )
        assertEquals(listOf("2", "3", "1"), LeseLogik.sortieren(liste, Sortierung.Standard).map { it.id })
        assertEquals(listOf("1", "3", "2"), LeseLogik.sortieren(liste, Sortierung.Aelteste).map { it.id })
        assertEquals(listOf("2", "1", "3"), LeseLogik.sortieren(liste, Sortierung.Alphabet).map { it.id })
    }

    @Test
    fun sucheFindetTitelNotizUndArtikel() {
        val liste = listOf(
            Eintrag(id = "1", url = "https://ploetzblog.de/roggen", titel = "Roggenbrot backen", seite = "ploetzblog.de", status = "Neu", gespeichert = "2026-12-01"),
            Eintrag(id = "2", url = "https://de.wikipedia.org/kobra", titel = "Kobra-Effekt", status = "Gelesen", gespeichert = "2026-12-03"),
            Eintrag(id = "3", url = "https://a.at/x", titel = "Etwas anderes", status = "Neu", gespeichert = "2026-12-02"),
        )
        val notizen = mapOf("2" to Notiz(id = "n2", eintrag = "2", gedanke = "Wie beim Brot: Menge statt Qualität"))
        val t = LeseLogik.suchen(liste, notizen, setOf("3"), "Brot")
        assertEquals(listOf("2", "3", "1"), t.map { it.eintrag.id })
        assertEquals(null, t.first { it.eintrag.id == "1" }.notizAusschnitt)
        assertTrue(t.first { it.eintrag.id == "2" }.notizAusschnitt!!.contains("Brot"))
        assertTrue(t.first { it.eintrag.id == "3" }.imArtikel)
        // Mehrere Wörter: alle müssen vorkommen
        assertEquals(listOf("1"), LeseLogik.suchen(liste, notizen, emptySet(), "roggen ploetzblog").map { it.eintrag.id })
        assertEquals(emptyList<Treffer>(), LeseLogik.suchen(liste, notizen, emptySet(), "   "))
    }

    @Test
    fun ausschnittUmDasWort() {
        val text = "a".repeat(80) + " Sauerteig " + "b".repeat(80)
        val s = LeseLogik.ausschnitt(text, "sauerteig", umfeld = 10)
        assertTrue(s.startsWith("…") && s.endsWith("…") && s.contains("Sauerteig"))
    }

    @Test
    fun mehrfachauswahlUmschaltenAlleUndBereinigen() {
        val a = LeseLogik.umschalten(emptySet(), "1")
        assertEquals(setOf("1"), a)
        assertEquals(emptySet<String>(), LeseLogik.umschalten(a, "1"))
        val sichtbar = listOf("1", "2", "3")
        assertEquals(setOf("1", "2", "3"), LeseLogik.alleOderKeine(sichtbar, setOf("2")))
        assertEquals(emptySet<String>(), LeseLogik.alleOderKeine(sichtbar, setOf("1", "2", "3")))
        assertEquals(emptySet<String>(), LeseLogik.alleOderKeine(emptyList(), emptySet()))
        assertEquals(setOf("2"), LeseLogik.auswahlBereinigen(setOf("2", "weg"), listOf(e("1"), e("2"))))
        assertEquals("1 Eintrag", LeseLogik.anzahlText(1))
        assertEquals("3 Einträge", LeseLogik.anzahlText(3))
    }

    @Test
    fun kategorienPflegen() {
        val liste = listOf(e("1", kategorie = "Kochen & Brot"), e("2", kategorie = "Brettspiele"), e("3", kategorie = ""))
        val k = LeseLogik.kategorien(null, liste)
        assertEquals(LeseLogik.KATEGORIEN + "Brettspiele", k)
        assertEquals(listOf("A", "Kochen & Brot", "Brettspiele"), LeseLogik.kategorien(listOf("A", "Kochen & Brot"), liste))
        assertEquals(mapOf("Kochen & Brot" to 1, "Brettspiele" to 1, "" to 1), LeseLogik.anzahlJeKategorie(liste))

        assertEquals("Bitte einen Namen eingeben.", LeseLogik.kategorieFehler("  ", k))
        assertEquals("„brettspiele“ gibt es schon.", LeseLogik.kategorieFehler("brettspiele", k))
        assertEquals(null, LeseLogik.kategorieFehler("Brettspiele", k, alt = "Brettspiele"))
        assertEquals(null, LeseLogik.kategorieFehler("Backen", k, alt = "Kochen & Brot"))

        assertEquals(listOf("X", "Neu"), LeseLogik.kategorieUmbenennen(listOf("X", "Alt"), "Alt", "Neu"))

        var m = LeseLogik.umbenennungMerken(emptyMap(), "Kochen & Brot", "Backen")
        m = LeseLogik.umbenennungMerken(m, "Backen", "Brot")
        assertEquals(mapOf("Kochen & Brot" to "Brot", "Backen" to "Brot"), m)
        assertEquals("Brot", LeseLogik.vorschlagFolgen("Kochen & Brot", m, listOf("Brot")))
        assertEquals(null, LeseLogik.vorschlagFolgen("Kochen & Brot", m, listOf("Anderes")))
        assertEquals("Wissen & Lernen", LeseLogik.vorschlagFolgen("Wissen & Lernen", m, LeseLogik.KATEGORIEN))
        // zurück auf den alten Namen: keine Schleife
        m = LeseLogik.umbenennungMerken(m, "Brot", "Kochen & Brot")
        assertEquals("Kochen & Brot", LeseLogik.vorschlagFolgen("Kochen & Brot", m, listOf("Kochen & Brot")))
        assertEquals(m, LeseLogik.umbenanntLesen(LeseLogik.umbenanntText(m)))
        assertEquals(listOf("a", "b"), LeseLogik.listeLesen(LeseLogik.listeText(listOf("a", "b"))))
        assertEquals(null, LeseLogik.listeLesen("kaputt"))
    }

    @Test
    fun zitatDazuFasstZusammen() {
        val z1 = LeseLogik.zitatDazu(emptyList(), "  Ein   Satz.\nNoch einer. ")
        assertEquals(listOf("Ein Satz. Noch einer."), z1)
        assertEquals(z1, LeseLogik.zitatDazu(z1, "Ein Satz."))
        assertEquals(listOf("Davor. Ein Satz. Noch einer. Danach."), LeseLogik.zitatDazu(z1, "Davor. Ein Satz. Noch einer. Danach."))
        assertEquals(z1, LeseLogik.zitatDazu(z1, "   "))
    }

    @Test
    fun restBeimLesen() {
        assertEquals("noch 8 Min.", LeseLogik.restText(1600, 0f))
        assertEquals("noch 4 Min.", LeseLogik.restText(1600, 0.5f))
        assertEquals("noch 1 Min.", LeseLogik.restText(1600, 0.95f))
        assertEquals("Fertig", LeseLogik.restText(1600, 1f))
    }

    @Test
    fun lesedauerUndFortschritt() {
        assertEquals(5, LeseLogik.woerter(listOf(Absatz("text", "Ein  Satz mit"), Absatz("punkt", " vier\nWörtern"))))
        assertEquals(null, LeseLogik.lesedauer(0))
        assertEquals("1 Min.", LeseLogik.lesedauer(30))
        assertEquals("8 Min.", LeseLogik.lesedauer(1600))
        assertEquals(null, LeseLogik.fortschrittText(0f))
        assertEquals("40 %", LeseLogik.fortschrittText(0.4f))
        assertEquals("zu Ende gelesen", LeseLogik.fortschrittText(0.99f))
        assertEquals("8 Min., 40 %", LeseLogik.leseHinweis(ArtikelInfo(1600, 0.4f)))
        assertEquals(null, LeseLogik.leseHinweis(ArtikelInfo(0, 0f)))
        assertEquals(null, LeseLogik.leseHinweis(null))
    }

    private fun video(id: String, status: String = "Neu") = e(id, status).copy(art = "Video", url = "https://www.youtube.com/watch?v=$id")

    @Test
    fun videosErkennenAnDerAdresse() {
        assertTrue(LeseLogik.istVideo("https://www.youtube.com/watch?v=abc"))
        assertTrue(LeseLogik.istVideo("https://youtu.be/abc"))
        assertTrue(LeseLogik.istVideo("https://m.youtube.com/shorts/abc"))
        assertTrue(LeseLogik.istVideo("https://vimeo.com/123"))
        assertTrue(LeseLogik.istVideo("https://www.ted.com/talks/brene_brown_the_power_of_vulnerability"))
        assertTrue(LeseLogik.istVideo("https://www.instagram.com/reel/C1abc/"))
        assertTrue(LeseLogik.istVideo("https://www.instagram.com/reels/C1abc/"))
        assertTrue(!LeseLogik.istVideo("https://www.instagram.com/p/C1abc/"))
        assertTrue(!LeseLogik.istVideo("https://www.ted.com/about"))
        assertTrue(!LeseLogik.istVideo("https://www.derstandard.at/story/123"))
    }

    @Test
    fun bereicheTrennenLesenUndVideos() {
        val liste = listOf(e("1"), e("2", status = "Gelesen"), video("3"), video("4", status = "Angefangen"), video("5", status = "Gelesen"))
        assertEquals(listOf("1"), LeseLogik.filtern(liste, Status.Neu, null).map { it.id })
        assertEquals(listOf("3"), LeseLogik.filtern(liste, Status.Neu, null, bereich = Bereich.Videos).map { it.id })
        // Altes Video mit „Gelesen“ steht unter „Gesehen“.
        assertEquals(listOf("5"), LeseLogik.filtern(liste, Status.Gesehen, null, bereich = Bereich.Videos).map { it.id })
        val v = LeseLogik.anzahlJeStatus(liste, null, Bereich.Videos)
        assertEquals(listOf(Status.Neu, Status.Angefangen, Status.Weiterverwenden, Status.Gesehen), v.keys.toList())
        assertEquals(1, v[Status.Angefangen])
        assertEquals(1, v[Status.Gesehen])
        assertEquals(1, LeseLogik.anzahlJeStatus(liste, null)[Status.Gelesen])
        // Suche: ohne Bereich überall, sonst nur im Bereich.
        assertEquals(5, LeseLogik.suchen(liste, emptyMap(), emptySet(), "T").size)
        assertEquals(3, LeseLogik.suchen(liste, emptyMap(), emptySet(), "T", bereich = Bereich.Videos).size)
    }

    @Test
    fun verschiebenRechnetDenStatusUm() {
        val w = e("1", status = "Wiedervorlage").copy(wiedervorlage = "2026-12-20 00:00:00.000Z")
        val alsVideo = LeseLogik.verschieben(w, Bereich.Videos)
        assertEquals("Video", alsVideo.art)
        assertEquals("Neu", alsVideo.status)
        assertEquals("", alsVideo.wiedervorlage)
        assertEquals("Gesehen", LeseLogik.verschieben(e("2", status = "Gelesen"), Bereich.Videos).status)
        assertEquals("Weiterverwenden", LeseLogik.verschieben(e("3", status = "Weiterverwenden"), Bereich.Videos).status)
        val zurueck = LeseLogik.verschieben(video("4", status = "Angefangen"), Bereich.Lesen)
        assertEquals("Artikel", zurueck.art)
        assertEquals("Neu", zurueck.status)
        assertEquals("Gelesen", LeseLogik.verschieben(video("5", status = "Gesehen"), Bereich.Lesen).status)
        // Gleicher Bereich: nichts ändert sich.
        val gleich = e("6")
        assertEquals(gleich, LeseLogik.verschieben(gleich, Bereich.Lesen))
    }

    @Test
    fun oeffnenMachtVideosAngefangen() {
        assertEquals("Angefangen", LeseLogik.beimOeffnen(video("1")).status)
        assertEquals("Gesehen", LeseLogik.beimOeffnen(video("2", status = "Gesehen")).status)
        assertEquals("Weiterverwenden", LeseLogik.beimOeffnen(video("3", status = "Weiterverwenden")).status)
        assertEquals("Neu", LeseLogik.beimOeffnen(e("4")).status) // Artikel bleiben, wie sie sind
    }

    @Test
    fun videosHabenKeineWiedervorlage() {
        val heute = LocalDate.of(2026, 12, 18)
        val alt = video("1", status = "Wiedervorlage").copy(wiedervorlage = "2026-12-01 00:00:00.000Z")
        val artikel = e("2", status = "Wiedervorlage").copy(wiedervorlage = "2026-12-01 00:00:00.000Z")
        assertEquals(listOf("2"), LeseLogik.faellig(listOf(alt, artikel), heute).map { it.id })
        assertEquals("Neu", LeseLogik.anzeigeStatus(alt))
    }

    @Test
    fun merktDenTagAnDemEtwasFertigWurde() {
        val heute = LocalDate.of(2026, 12, 25)
        val neu = e("1", status = "Neu")
        val gelesen = LeseLogik.mitFertigTag(neu.copy(status = "Gelesen"), neu, heute)
        assertEquals("2026-12-25", gelesen.fertigAm)
        // Später weiterverwenden oder ein Abgleich ohne das Feld ändern den Tag nicht
        val morgen = heute.plusDays(1)
        assertEquals("2026-12-25", LeseLogik.mitFertigTag(gelesen.copy(status = "Weiterverwenden"), gelesen, morgen).fertigAm)
        assertEquals("2026-12-25", LeseLogik.mitFertigTag(gelesen.copy(fertigAm = ""), gelesen, morgen).fertigAm)
        // Zurück auf „Neu“ vergisst ihn, „Rückgängig“ bringt den alten wieder
        val zurueck = LeseLogik.mitFertigTag(gelesen.copy(status = "Neu"), gelesen, morgen)
        assertEquals("", zurueck.fertigAm)
        assertEquals("2026-12-25", LeseLogik.mitFertigTag(gelesen, zurueck, morgen).fertigAm)
        // Schon fertig vom Heimserver gekommen, oder vor dieser Fassung gelesen: Tag unbekannt
        assertEquals("", LeseLogik.mitFertigTag(e("2", status = "Gelesen"), null, heute).fertigAm)
        assertEquals("", LeseLogik.mitFertigTag(e("2", status = "Gelesen"), e("2", status = "Gelesen"), heute).fertigAm)
    }

    @Test
    fun angefangenesFuerDenKopf() {
        val a = e("1", status = "Neu").copy(gespeichert = "2026-12-01")
        val b = e("2", status = "Neu").copy(gespeichert = "2026-12-02")
        val infos = mapOf("1" to ArtikelInfo(500, 0.4f), "2" to ArtikelInfo(500, 0f))
        assertEquals("1", LeseLogik.angefangen(listOf(a, b), infos, emptyMap())?.id)
        assertEquals(null, LeseLogik.angefangen(listOf(a.copy(status = "Gelesen"), b), infos, emptyMap()))
    }
}
