package at.lukas.sbhome.leseliste

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoLogikTest {
    @Test
    fun quelleErkennen() {
        val yt = VideoQuelle.YouTube("dQw4w9WgXcQ")
        assertEquals(yt, VideoLogik.quelle("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=42s"))
        assertEquals(yt, VideoLogik.quelle("https://m.youtube.com/watch?feature=share&v=dQw4w9WgXcQ"))
        assertEquals(yt, VideoLogik.quelle("https://youtu.be/dQw4w9WgXcQ?si=abc"))
        assertEquals(yt, VideoLogik.quelle("https://www.youtube.com/shorts/dQw4w9WgXcQ"))
        assertEquals(yt, VideoLogik.quelle("https://www.youtube.com/live/dQw4w9WgXcQ?feature=share"))
        assertEquals(VideoQuelle.Seite, VideoLogik.quelle("https://www.youtube.com/@kanal"))
        assertEquals(VideoQuelle.Vimeo("76979871"), VideoLogik.quelle("https://vimeo.com/76979871"))
        assertEquals(VideoQuelle.Vimeo("76979871"), VideoLogik.quelle("https://vimeo.com/channels/staffpicks/76979871"))
        assertEquals(VideoQuelle.Seite, VideoLogik.quelle("https://www.ted.com/talks/brene_brown_the_power_of_vulnerability"))
        assertEquals(VideoQuelle.Extern, VideoLogik.quelle("https://www.instagram.com/reel/C1abc/"))
        assertEquals(VideoQuelle.Extern, VideoLogik.quelle("https://www.tiktok.com/@a/video/123"))
    }

    @Test
    fun startzeitAusDerAdresse() {
        assertEquals(42.0, VideoLogik.startAusUrl("https://youtu.be/dQw4w9WgXcQ?t=42")!!, 0.0)
        assertEquals(42.0, VideoLogik.startAusUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=42s")!!, 0.0)
        assertEquals(90.0, VideoLogik.startAusUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=1m30s")!!, 0.0)
        assertEquals(3723.0, VideoLogik.startAusUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=1h2m3s")!!, 0.0)
        assertEquals(15.0, VideoLogik.startAusUrl("https://vimeo.com/76979871#t=15s")!!, 0.0)
        assertNull(VideoLogik.startAusUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertNull(VideoLogik.startAusUrl("https://beispiel.at/?t=abc"))
    }

    @Test
    fun zeitenAlsText() {
        assertEquals("0:00", VideoLogik.zeitText(0.0))
        assertEquals("4:05", VideoLogik.zeitText(245.4))
        assertEquals("1:02:03", VideoLogik.zeitText(3723.0))
        assertEquals("bei 4:30 von 12:00", VideoLogik.standText(VideoStand(270.0, 720.0)))
        assertEquals("bei 4:30", VideoLogik.standText(VideoStand(270.0)))
        assertNull(VideoLogik.standText(VideoStand(2.0, 720.0)))
        assertEquals(0.375f, VideoStand(270.0, 720.0).anteil, 0.001f)
    }

    @Test
    fun startBeiGemerkterStelle() {
        val url = "https://youtu.be/dQw4w9WgXcQ?t=42"
        assertEquals(42.0, VideoLogik.startBei(url, null), 0.0)
        assertEquals(100.0, VideoLogik.startBei(url, VideoStand(100.0, 600.0)), 0.0)
        assertEquals(0.0, VideoLogik.startBei(url, VideoStand(595.0, 600.0)), 0.0) // fast fertig: von vorn
    }

    @Test
    fun linkFuerDenFernseher() {
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=270s", VideoLogik.fernsehLink("https://youtu.be/dQw4w9WgXcQ", 270.6))
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", VideoLogik.fernsehLink("https://youtu.be/dQw4w9WgXcQ?t=5", 0.0))
        assertEquals("https://www.ted.com/talks/x", VideoLogik.fernsehLink("https://www.ted.com/talks/x", 30.0))
    }

    @Test
    fun standAusDemSkript() {
        assertEquals(VideoStand(12.5, 300.0), VideoLogik.standLesen("\"[12.5,300]\""))
        assertEquals(VideoStand(12.5, 0.0), VideoLogik.standLesen("\"[12.5,0]\""))
        assertNull(VideoLogik.standLesen("null"))
        assertNull(VideoLogik.standLesen(null))
        assertNull(VideoLogik.standLesen("\"kaputt\""))
    }

    @Test
    fun playerSeiteEnthaeltIdUndStart() {
        val yt = VideoLogik.playerHtml(VideoQuelle.YouTube("dQw4w9WgXcQ"), 90.7)
        assertTrue(yt.contains("videoId:\"dQw4w9WgXcQ\""))
        assertTrue(yt.contains("start:90"))
        assertTrue(yt.contains(VideoLogik.HERKUNFT))
        val vimeo = VideoLogik.playerHtml(VideoQuelle.Vimeo("76979871"), 15.0)
        assertTrue(vimeo.contains("player.vimeo.com/video/76979871?playsinline=1#t=15s"))
        assertTrue(VideoLogik.seitenSkript(30.0).contains("start=30"))
    }

    @Test
    fun zeitmarkenFinden() {
        val text = "Bei 4:30 gute Übung\n12:34 Dehnen, dann 1:02:03 Ende. Nicht 2026-12-18 oder 123:45:678"
        val z = VideoLogik.zeitmarken(text)
        assertEquals(listOf(270.0, 754.0, 3723.0), z.map { it.sekunden })
        assertEquals("4:30", text.substring(z[0].bereich))
        assertEquals("1:02:03", text.substring(z[2].bereich))
    }

    @Test
    fun zeitAnhaengenUndEinfuegen() {
        assertEquals("4:30 ", VideoLogik.zeitAnhaengen("", 270.0))
        assertEquals("Gut\n4:30 ", VideoLogik.zeitAnhaengen("Gut\n", 270.0))
        assertEquals("Ab 4:30 weiter" to 8, VideoLogik.zeitEinfuegen("Ab weiter", 3, 270.0))
        assertEquals("Ab 4:30 weiter" to 7, VideoLogik.zeitEinfuegen("Ab weiter", 2, 270.0))
        assertEquals("4:30 " to 5, VideoLogik.zeitEinfuegen("", 0, 270.0))
    }

    @Test
    fun markdownMitZeitLinks() {
        val e = Eintrag(id = "1", url = "https://youtu.be/dQw4w9WgXcQ", titel = "Dehnen", art = "Video")
        val md = LeseLogik.alsMarkdown(e, Notiz(id = "n", eintrag = "1", gedanke = "4:30 Hüfte"))
        assertTrue(md.contains("[4:30](https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=270s) Hüfte"))
        val artikel = e.copy(art = "Artikel")
        assertTrue(LeseLogik.alsMarkdown(artikel, Notiz(id = "n", eintrag = "1", gedanke = "4:30 Hüfte")).contains("\n4:30 Hüfte"))
        assertEquals("4:30 TED", VideoLogik.zeitenVerlinken("4:30 TED", "https://www.ted.com/talks/x"))
    }
}
