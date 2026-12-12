package at.lukas.sbhome.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateLogikTest {

    private fun release(tag: String, apk: Boolean = true) = GitHubRelease(
        tagName = tag,
        body = "Neu: Test",
        assets = if (apk) listOf(GitHubAsset("sb-home.apk", "https://example.org/sb-home.apk")) else emptyList(),
    )

    @Test
    fun versionCodeKommtAusLetzterZahlImTag() {
        assertEquals(12, UpdateLogik.versionCodeAusTag("v0.1.12"))
        assertNull(UpdateLogik.versionCodeAusTag("ohne-zahl"))
    }

    @Test
    fun neueresReleaseIstUpdate() {
        val update = UpdateLogik.updateAus(release("v0.1.5"), aktuellerVersionCode = 4)
        assertNotNull(update)
        assertEquals(5, update!!.versionCode)
        assertEquals("0.1.5", update.versionName)
    }

    @Test
    fun gleichesOderAelteresReleaseIstKeinUpdate() {
        assertNull(UpdateLogik.updateAus(release("v0.1.5"), aktuellerVersionCode = 5))
        assertNull(UpdateLogik.updateAus(release("v0.1.3"), aktuellerVersionCode = 5))
    }

    @Test
    fun releaseOhneApkIstKeinUpdate() {
        assertNull(UpdateLogik.updateAus(release("v0.1.9", apk = false), aktuellerVersionCode = 1))
    }

    @Test
    fun githubAntwortWirdGelesen() {
        val text = """
            {"tag_name":"v0.1.7","name":"x","body":"b","draft":false,
             "assets":[{"name":"sb-home.apk","browser_download_url":"https://e/x.apk","size":1}]}
        """.trimIndent()
        val r = UpdateLogik.releaseLesen(text)
        assertEquals("v0.1.7", r.tagName)
        assertEquals("https://e/x.apk", r.assets.single().downloadUrl)
    }

    @Test
    fun jederZehnteStartPrueft() {
        assertFalse(UpdateLogik.sollAutomatischPruefen(1))
        assertFalse(UpdateLogik.sollAutomatischPruefen(9))
        assertTrue(UpdateLogik.sollAutomatischPruefen(10))
        assertTrue(UpdateLogik.sollAutomatischPruefen(20))
    }
}
