package at.lukas.sbhome.todo.microsoft

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class MicrosoftLogikTest {
    private val wien = ZoneId.of("Europe/Vienna")
    private val heute = LocalDate.of(2026, 12, 13)

    @Test
    fun challengeIstSha256AlsBase64Url() {
        // Gegengerechnet mit Python: urlsafe_b64encode(sha256(verifier)) ohne „=“
        assertEquals(
            "_1e7_OHsrxGdpwzaECTFu6a705nwto-7UWHHmm2MvHA",
            MicrosoftLogik.challenge("dBjftJeZ4CVP-1B5jWj6rVrGcnTj2nJ2"),
        )
    }

    @Test
    fun verifierHatGueltigeLaengeUndIstZufaellig() {
        val a = MicrosoftLogik.verifier()
        assertTrue(a.length in 43..128)
        assertTrue(a.all { it.isLetterOrDigit() || it == '-' || it == '_' })
        assertNotEquals(a, MicrosoftLogik.verifier())
    }

    @Test
    fun anmeldeAdresseEnthaeltAllesNoetige() {
        val url = MicrosoftLogik.anmeldeAdresse("abc-123", "CH", "ST")
        assertTrue(url.startsWith("https://login.microsoftonline.com/consumers/oauth2/v2.0/authorize?"))
        assertTrue(url.contains("client_id=abc-123"))
        assertTrue(url.contains("redirect_uri=at.lukas.sbhome%3A%2F%2Ftodo"))
        assertTrue(url.contains("scope=Tasks.ReadWrite%20offline_access"))
        assertTrue(url.contains("code_challenge=CH&code_challenge_method=S256"))
        assertTrue(url.contains("state=ST"))
    }

    @Test
    fun tokenMitPufferVorAblauf() {
        val t = MicrosoftLogik.tokenLesen("""{"access_token":"A","refresh_token":"R","expires_in":3600}""", jetzt = 1_000)
        assertEquals("A", t.zugang)
        assertEquals("R", t.erneuern)
        assertEquals(1_000 + 3_540_000L, t.ablauf)
    }

    @Test
    fun tokenOhneNeuenRefreshTokenBehaeltDenAlten() {
        val t = MicrosoftLogik.tokenLesen("""{"access_token":"A","expires_in":"60"}""", jetzt = 0, altesErneuern = "ALT")
        assertEquals("ALT", t.erneuern)
        assertEquals(0L, t.ablauf)
    }

    @Test
    fun abgelaufeneAnmeldungErkennen() {
        assertTrue(MicrosoftLogik.istAbgelaufen("""{"error":"invalid_grant","error_description":"AADSTS70008"}"""))
        assertFalse(MicrosoftLogik.istAbgelaufen("""{"error":"temporarily_unavailable"}"""))
        assertFalse(MicrosoftLogik.istAbgelaufen("<html>Fehler</html>"))
    }

    @Test
    fun listenLesen() {
        val listen = MicrosoftLogik.listenLesen(
            """{"value":[
              {"id":"L1","displayName":"Aufgaben","wellknownListName":"defaultList"},
              {"id":"L2","displayName":"Haushalt","wellknownListName":"none"}]}""",
        )
        assertEquals(listOf(MsListe("L1", "Aufgaben", true), MsListe("L2", "Haushalt", false)), listen)
    }

    @Test
    fun aufgabenLesenMitDatumUndWichtigkeit() {
        val a = MicrosoftLogik.aufgabenLesen(
            """{"value":[
              {"id":"T1","title":" Müll raus ","status":"notStarted","importance":"high",
               "dueDateTime":{"dateTime":"2026-12-12T23:00:00.0000000","timeZone":"UTC"}},
              {"id":"T2","title":"Fertig","status":"completed"},
              {"id":"T3","title":"","status":"inProgress","importance":"normal"}]}""",
            liste = "L2",
            zone = wien,
        )
        assertEquals(2, a.size)
        assertEquals(MsAufgabe("T1", "L2", "Müll raus", heute, wichtig = true), a[0])
        assertEquals("(ohne Titel)", a[1].titel)
        assertNull(a[1].faellig)
    }

    @Test
    fun datumMitMitternachtInUtcBleibtDerselbeTag() {
        val due = kotlinx.serialization.json.Json.parseToJsonElement(
            """{"dateTime":"2026-12-13T00:00:00.0000000","timeZone":"UTC"}""",
        ) as kotlinx.serialization.json.JsonObject
        assertEquals(heute, MicrosoftLogik.datum(due, wien))
    }

    @Test
    fun naechsteSeite() {
        assertEquals("https://x/next", MicrosoftLogik.naechsteSeite("""{"value":[],"@odata.nextLink":"https://x/next"}"""))
        assertNull(MicrosoftLogik.naechsteSeite("""{"value":[]}"""))
    }

    @Test
    fun faelligFiltertUndSortiert() {
        val a = listOf(
            MsAufgabe("1", "L", "morgen", heute.plusDays(1), false),
            MsAufgabe("2", "L", "heute b", heute, false),
            MsAufgabe("3", "L", "heute a wichtig", heute, true),
            MsAufgabe("4", "L", "alt", heute.minusDays(3), false),
            MsAufgabe("5", "L", "ohne", null, true),
        )
        assertEquals(listOf("4", "3", "2"), MicrosoftLogik.faellig(a, heute).map { it.id })
        assertEquals(listOf("4", "3", "2", "1", "5"), MicrosoftLogik.sortiert(a).map { it.id })
    }

    @Test
    fun faelligText() {
        assertEquals("Heute", MicrosoftLogik.faelligText(heute, heute))
        assertEquals("Morgen", MicrosoftLogik.faelligText(heute.plusDays(1), heute))
        assertEquals("Gestern", MicrosoftLogik.faelligText(heute.minusDays(1), heute))
        assertEquals("seit 4 Tagen", MicrosoftLogik.faelligText(heute.minusDays(4), heute))
        assertEquals("Di., 15.12.", MicrosoftLogik.faelligText(heute.plusDays(2), heute))
    }

    @Test
    fun neueAufgabeUndStatus() {
        assertEquals("""{"title":"Brot"}""", MicrosoftLogik.neueAufgabe(" Brot ", null, wien))
        assertEquals(
            """{"title":"Brot","dueDateTime":{"dateTime":"2026-12-13T00:00:00","timeZone":"Europe/Vienna"}}""",
            MicrosoftLogik.neueAufgabe("Brot", heute, wien),
        )
        assertEquals("""{"status":"completed"}""", MicrosoftLogik.statusAenderung(true))
        assertEquals("""{"status":"notStarted"}""", MicrosoftLogik.statusAenderung(false))
    }

    @Test
    fun rueckmeldungLesen() {
        assertEquals(MicrosoftLogik.Rueckmeldung("C", "S", null), MicrosoftLogik.rueckmeldung(mapOf("code" to "C", "state" to "S")))
        assertEquals("Abgebrochen", MicrosoftLogik.rueckmeldung(mapOf("error" to "access_denied", "error_description" to "Abgebrochen")).fehler)
    }
}
