package at.lukas.sbhome.todo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class TodoLogikTest {
    private val wien = ZoneId.of("Europe/Vienna")
    private val heute = LocalDate.of(2026, 12, 13)

    @Test
    fun challengeIstSha256AlsBase64Url() {
        // Gegengerechnet mit Python: urlsafe_b64encode(sha256(verifier)) ohne „=“
        assertEquals(
            "_1e7_OHsrxGdpwzaECTFu6a705nwto-7UWHHmm2MvHA",
            TodoLogik.challenge("dBjftJeZ4CVP-1B5jWj6rVrGcnTj2nJ2"),
        )
    }

    @Test
    fun verifierHatGueltigeLaengeUndIstZufaellig() {
        val a = TodoLogik.verifier()
        assertTrue(a.length in 43..128)
        assertTrue(a.all { it.isLetterOrDigit() || it == '-' || it == '_' })
        assertNotEquals(a, TodoLogik.verifier())
    }

    @Test
    fun anmeldeAdresseEnthaeltAllesNoetige() {
        val url = TodoLogik.anmeldeAdresse("abc-123", "CH", "ST")
        assertTrue(url.startsWith("https://login.microsoftonline.com/consumers/oauth2/v2.0/authorize?"))
        assertTrue(url.contains("client_id=abc-123"))
        assertTrue(url.contains("redirect_uri=at.lukas.sbhome%3A%2F%2Ftodo"))
        assertTrue(url.contains("scope=Tasks.ReadWrite%20offline_access"))
        assertTrue(url.contains("code_challenge=CH&code_challenge_method=S256"))
        assertTrue(url.contains("state=ST"))
    }

    @Test
    fun tokenMitPufferVorAblauf() {
        val t = TodoLogik.tokenLesen("""{"access_token":"A","refresh_token":"R","expires_in":3600}""", jetzt = 1_000)
        assertEquals("A", t.zugang)
        assertEquals("R", t.erneuern)
        assertEquals(1_000 + 3_540_000L, t.ablauf)
    }

    @Test
    fun tokenOhneNeuenRefreshTokenBehaeltDenAlten() {
        val t = TodoLogik.tokenLesen("""{"access_token":"A","expires_in":"60"}""", jetzt = 0, altesErneuern = "ALT")
        assertEquals("ALT", t.erneuern)
        assertEquals(0L, t.ablauf)
    }

    @Test
    fun abgelaufeneAnmeldungErkennen() {
        assertTrue(TodoLogik.istAbgelaufen("""{"error":"invalid_grant","error_description":"AADSTS70008"}"""))
        assertFalse(TodoLogik.istAbgelaufen("""{"error":"temporarily_unavailable"}"""))
        assertFalse(TodoLogik.istAbgelaufen("<html>Fehler</html>"))
    }

    @Test
    fun listenLesen() {
        val listen = TodoLogik.listenLesen(
            """{"value":[
              {"id":"L1","displayName":"Aufgaben","wellknownListName":"defaultList"},
              {"id":"L2","displayName":"Haushalt","wellknownListName":"none"}]}""",
        )
        assertEquals(listOf(TodoListe("L1", "Aufgaben", true), TodoListe("L2", "Haushalt", false)), listen)
    }

    @Test
    fun aufgabenLesenMitDatumUndWichtigkeit() {
        val a = TodoLogik.aufgabenLesen(
            """{"value":[
              {"id":"T1","title":" Müll raus ","status":"notStarted","importance":"high",
               "dueDateTime":{"dateTime":"2026-12-12T23:00:00.0000000","timeZone":"UTC"}},
              {"id":"T2","title":"Fertig","status":"completed"},
              {"id":"T3","title":"","status":"inProgress","importance":"normal"}]}""",
            liste = "L2",
            zone = wien,
        )
        assertEquals(2, a.size)
        assertEquals(Aufgabe("T1", "L2", "Müll raus", heute, wichtig = true), a[0])
        assertEquals("(ohne Titel)", a[1].titel)
        assertNull(a[1].faellig)
    }

    @Test
    fun datumMitMitternachtInUtcBleibtDerselbeTag() {
        val due = kotlinx.serialization.json.Json.parseToJsonElement(
            """{"dateTime":"2026-12-13T00:00:00.0000000","timeZone":"UTC"}""",
        ) as kotlinx.serialization.json.JsonObject
        assertEquals(heute, TodoLogik.datum(due, wien))
    }

    @Test
    fun naechsteSeite() {
        assertEquals("https://x/next", TodoLogik.naechsteSeite("""{"value":[],"@odata.nextLink":"https://x/next"}"""))
        assertNull(TodoLogik.naechsteSeite("""{"value":[]}"""))
    }

    @Test
    fun faelligFiltertUndSortiert() {
        val a = listOf(
            Aufgabe("1", "L", "morgen", heute.plusDays(1), false),
            Aufgabe("2", "L", "heute b", heute, false),
            Aufgabe("3", "L", "heute a wichtig", heute, true),
            Aufgabe("4", "L", "alt", heute.minusDays(3), false),
            Aufgabe("5", "L", "ohne", null, true),
        )
        assertEquals(listOf("4", "3", "2"), TodoLogik.faellig(a, heute).map { it.id })
        assertEquals(listOf("4", "3", "2", "1", "5"), TodoLogik.sortiert(a).map { it.id })
    }

    @Test
    fun faelligText() {
        assertEquals("Heute", TodoLogik.faelligText(heute, heute))
        assertEquals("Morgen", TodoLogik.faelligText(heute.plusDays(1), heute))
        assertEquals("Gestern", TodoLogik.faelligText(heute.minusDays(1), heute))
        assertEquals("seit 4 Tagen", TodoLogik.faelligText(heute.minusDays(4), heute))
        assertEquals("Di., 15.12.", TodoLogik.faelligText(heute.plusDays(2), heute))
    }

    @Test
    fun neueAufgabeUndStatus() {
        assertEquals("""{"title":"Brot"}""", TodoLogik.neueAufgabe(" Brot ", null, wien))
        assertEquals(
            """{"title":"Brot","dueDateTime":{"dateTime":"2026-12-13T00:00:00","timeZone":"Europe/Vienna"}}""",
            TodoLogik.neueAufgabe("Brot", heute, wien),
        )
        assertEquals("""{"status":"completed"}""", TodoLogik.statusAenderung(true))
        assertEquals("""{"status":"notStarted"}""", TodoLogik.statusAenderung(false))
    }

    @Test
    fun rueckmeldungLesen() {
        assertEquals(TodoLogik.Rueckmeldung("C", "S", null), TodoLogik.rueckmeldung(mapOf("code" to "C", "state" to "S")))
        assertEquals("Abgebrochen", TodoLogik.rueckmeldung(mapOf("error" to "access_denied", "error_description" to "Abgebrochen")).fehler)
    }
}
