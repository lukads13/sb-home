package at.lukas.sbhome.notizen

import org.junit.Assert.assertEquals
import org.junit.Test

class EingangLogikTest {
    @Test
    fun linkWirdQuelle() {
        assertEquals(
            EingangLogik.Geteilt("Rezept Linsen", "", "Rezept Linsen", "https://a.at/linsen"),
            EingangLogik.geteilt("https://a.at/linsen", "Rezept Linsen"),
        )
        assertEquals("a.at", EingangLogik.geteilt("https://www.a.at/x?y=1", "").titel)
        val zitat = EingangLogik.geteilt("\"Ein Satz.\"\n https://a.at/x", "")
        assertEquals("\"Ein Satz.\"", zitat.text)
        assertEquals("https://a.at/x", zitat.quelleUrl)
        assertEquals("", zitat.titel)
    }

    @Test
    fun linkImSatzUndMehrereLinksBleibenStehen() {
        val mitten = EingangLogik.geteilt("Schau https://a.at an", "")
        assertEquals("Schau https://a.at an", mitten.text)
        assertEquals("https://a.at", mitten.quelleUrl)
        val zwei = EingangLogik.geteilt("https://a.at https://b.at", "")
        assertEquals("https://a.at https://b.at", zwei.text)
        assertEquals("", zwei.quelleUrl)
        assertEquals(true, EingangLogik.geteilt("  ", "").leer)
    }

    @Test
    fun einfacherTextBleibtWieGetippt() {
        assertEquals("Eins  \nZwei\n\nDrei", EingangLogik.alsMarkdown("Eins\nZwei\n\n\nDrei"))
        assertEquals("5 \\* 3 a\\_b &lt;x> &amp;", EingangLogik.alsMarkdown("5 * 3 a_b <x> &"))
        assertEquals("\\#kein Titel", EingangLogik.alsMarkdown("#kein Titel"))
        assertEquals("C\\+\\+", EingangLogik.alsMarkdown("C++"))
    }

    @Test
    fun getippteListenWerdenListen() {
        assertEquals("Einkauf\n\n- Milch\n- Brot\n\nbis Freitag", EingangLogik.alsMarkdown("Einkauf\n- Milch\n• Brot\nbis Freitag"))
        assertEquals("- [ ] a\n- [x] b", EingangLogik.alsMarkdown("[] a\n[x] b"))
        assertEquals("1. a\n2. b", EingangLogik.alsMarkdown("1. a\n2. b"))
    }

    @Test
    fun markdownBleibt() {
        val md = "## Titel\n\n- **a**\n- b"
        assertEquals(md, EingangLogik.alsMarkdown(md))
    }
}
