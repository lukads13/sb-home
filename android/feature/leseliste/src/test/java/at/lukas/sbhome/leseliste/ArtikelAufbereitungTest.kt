package at.lukas.sbhome.leseliste

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtikelAufbereitungTest {
    private val lang = "Wort ".repeat(60)

    @Test
    fun behaeltUeberschriftenListenUndBilderEntferntSkripte() {
        val doc = Jsoup.parse(
            """<div id="a"><h1>Titel im Text</h1><p onclick="x()">Ein <b>fetter</b> Satz $lang</p>
               <script>alert(1)</script><nav>Menü</nav>
               <h3>Zwischen</h3><ul><li>eins</li><li>zwei</li></ul>
               <img data-src="/bild.jpg" alt="Ein Bild"><a href="javascript:x()">böse</a><a href="/mehr">mehr</a>
               <div><span>in Hülle</span></div></div>""",
            "https://beispiel.at/artikel/1",
        )
        val html = ArtikelAufbereitung.html(doc.getElementById("a"))
        assertTrue(html.contains("<h2>Titel im Text</h2>"))
        assertTrue(html.contains("<p>Ein <b>fetter</b> Satz"))
        assertTrue(html.contains("<h3>Zwischen</h3><ul><li>eins</li><li>zwei</li></ul>"))
        assertTrue(html.contains("<img src=\"https://beispiel.at/bild.jpg\" alt=\"Ein Bild\" loading=\"lazy\">"))
        assertTrue(html.contains("<a href=\"https://beispiel.at/mehr\">mehr</a>"))
        assertTrue(html.contains("böse") && !html.contains("javascript"))
        assertTrue(html.contains("in Hülle"))
        assertFalse(html.contains("script") || html.contains("onclick") || html.contains("Menü"))

        val absaetze = ArtikelAufbereitung.absaetze(doc.getElementById("a"))
        assertEquals(Absatz("ueberschrift", "Titel im Text"), absaetze.first())
        assertTrue(absaetze.contains(Absatz("punkt", "zwei")))
    }

    @Test
    fun zuWenigTextIstKeinArtikel() {
        val doc = Jsoup.parse("<div id='a'><p>Kurz.</p></div>")
        assertNull(ArtikelAufbereitung.ausElement(doc.getElementById("a")))
    }

    @Test
    fun jsonLdUndAmpAlsRueckfall() {
        val doc = Jsoup.parse(
            """<html><head><link rel="amphtml" href="/amp/1">
               <script type="application/ld+json">{"@graph":[{"@type":"WebPage"},{"@type":"NewsArticle","articleBody":"Erster Absatz $lang\n\nZweiter <Absatz>"}]}</script>
               <script type="application/ld+json">kaputt</script></head><body></body></html>""",
            "https://beispiel.at/artikel/1",
        )
        val text = ArtikelAufbereitung.jsonLdText(doc)!!
        val a = ArtikelAufbereitung.ausText(text)
        assertEquals(2, a.absaetze.size)
        assertTrue(a.html.endsWith("<p>Zweiter &lt;Absatz&gt;</p>"))
        assertEquals("https://beispiel.at/amp/1", ArtikelAufbereitung.ampAdresse(doc))
        assertNull(ArtikelAufbereitung.jsonLdText(Jsoup.parse("<p>nichts</p>")))
    }

    @Test
    fun alteAbsaetzeWerdenZuHtml() {
        val html = ArtikelAufbereitung.ausAbsaetzen(
            listOf(Absatz("ueberschrift", "Ü"), Absatz("punkt", "a"), Absatz("punkt", "b"), Absatz("text", "x & y")),
        )
        assertEquals("<h2>Ü</h2><ul><li>a</li><li>b</li></ul><p>x &amp; y</p>", html)
    }

    @Test
    fun leseSeiteEnthaeltTitelUndEinstellungen() {
        val farben = LeseFarben(hinter = "#1D1733", schrift = "#F4F0FF", leise = "#B8AFD6", linie = "#3D3361", mark = "#392F5C", link = "#B98CF2")
        val s = LeseSeite.html("Titel <mit> Zeichen", "beispiel.at", "<p>Inhalt</p>", farben, groesse = 20)
        assertTrue(s.contains("Titel &lt;mit&gt; Zeichen"))
        assertTrue(s.contains("<main id=\"artikel\"><p>Inhalt</p></main>"))
        assertTrue(s.contains("--groesse: 20px; --hinter: #1D1733; --schrift: #F4F0FF;"))
        assertTrue(LeseSeite.einstellenAufruf(farben, 22).let { it.startsWith("window.einstellen({\"hinter\":\"#1D1733\"") && it.endsWith("}, 22);") })
        assertEquals("window.markieren([\"a \\\"b\\\"\"]);", LeseSeite.markierenAufruf(listOf("a \"b\"")))
    }
}
