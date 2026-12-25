package at.lukas.sbhome.todo

import android.content.Context
import at.lukas.sbhome.core.daten.AbgleichLogik
import at.lukas.sbhome.core.daten.Art
import at.lukas.sbhome.core.daten.HeimserverAbgleich
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate

/**
 * Alle Änderungen am To-do laufen hier durch: zuerst in den Speicher am Handy (sofort sichtbar,
 * auch offline), dann in die Warteschlange für den Heimserver.
 */
class TodoAenderungen(private val context: Context) {
    private val speicher = TodoSpeicher.von(context)
    private val sperre = Mutex()

    private companion object {
        /** Zuletzt außerhalb der Seite abgehakt: Stand vorher und Id der Kopie, für „Rückgängig“. */
        val zuletzt = java.util.concurrent.ConcurrentHashMap<String, Pair<Aufgabe, String?>>()
    }

    suspend fun listeAnlegen(name: String, geteilt: Boolean, reihenfolge: Int): Liste {
        val l = Liste(AbgleichLogik.neueId(), name.trim(), speicher.meta(TodoSpeicher.ICH).orEmpty(), geteilt, reihenfolge)
        val felder = TodoJson.felder(l)
        speicher.uebernehmen(Sammlung.LISTEN, listOf(TodoJson.mitId(l.id, felder)), emptyList())
        HeimserverAbgleich.aendern(context, Sammlung.LISTEN, l.id, Art.Anlegen, felder)
        return l
    }

    suspend fun listeAendern(neu: Liste) {
        val alt = speicher.roh(Sammlung.LISTEN, neu.id) ?: return
        val felder = TodoJson.felder(neu)
        val diff = TodoJson.unterschied(alt, felder)
        if (diff.isEmpty()) return
        speicher.uebernehmen(Sammlung.LISTEN, listOf(TodoJson.mitId(neu.id, JsonMerge.ueber(alt, felder))), emptyList())
        HeimserverAbgleich.aendern(context, Sammlung.LISTEN, neu.id, Art.Aendern, diff)
    }

    /** Löscht die Liste mit ihren Aufgaben. Am Heimserver löscht PocketBase die Aufgaben mit. */
    suspend fun listeLoeschen(l: Liste, aufgabenIds: Collection<String>) {
        speicher.uebernehmen(Sammlung.AUFGABEN, emptyList(), aufgabenIds)
        speicher.uebernehmen(Sammlung.LISTEN, emptyList(), listOf(l.id))
        HeimserverAbgleich.aendern(context, Sammlung.LISTEN, l.id, Art.Loeschen)
    }

    suspend fun aufgabeAnlegen(liste: String, titel: String, jetzt: Instant = Instant.now(), faellig: LocalDate? = null): Aufgabe {
        val a = Aufgabe(id = AbgleichLogik.neueId(), liste = liste, titel = titel.trim(), erstelltAm = jetzt, faellig = faellig)
        anlegen(a)
        return a
    }

    private suspend fun anlegen(a: Aufgabe) {
        val felder = TodoJson.felder(a)
        speicher.uebernehmen(Sammlung.AUFGABEN, listOf(TodoJson.mitId(a.id, felder)), emptyList())
        HeimserverAbgleich.aendern(context, Sammlung.AUFGABEN, a.id, Art.Anlegen, felder)
    }

    /**
     * Hakt eine Aufgabe ab. Bei einer wiederkehrenden entsteht eine erledigte Kopie, und die Aufgabe
     * rückt auf den nächsten Termin. Gibt die Id der Kopie zurück (für „Rückgängig“), sonst null.
     */
    suspend fun abhaken(id: String, jetzt: Instant, heute: LocalDate, nurAbhaken: Boolean = false): String? = sperre.withLock {
        val alt = speicher.roh(Sammlung.AUFGABEN, id)?.let { TodoJson.aufgabe(TodoJson.mitId(id, it)) } ?: return@withLock null
        // Aus der Benachrichtigung: eine schon erledigte Aufgabe nicht wieder öffnen
        if (nurAbhaken && alt.erledigt) return@withLock null
        val w = Wiederholung.aus(alt.wiederholung)
        if (w == null || alt.erledigt) {
            aufgabeAendern(TodoLogik.abhaken(alt, !alt.erledigt, jetzt))
            return@withLock null
        }
        val r = WiederholLogik.abhaken(alt, w, AbgleichLogik.neueId(), jetzt, heute)
        anlegen(r.kopie)
        aufgabeAendern(r.naechste)
        r.kopie.id
    }

    /** Speichert die geänderte Aufgabe und schickt nur die geänderten Felder. */
    suspend fun aufgabeAendern(neu: Aufgabe) {
        val alt = speicher.roh(Sammlung.AUFGABEN, neu.id) ?: return
        val felder = TodoJson.felder(neu)
        val diff = TodoJson.unterschied(alt, felder)
        if (diff.isEmpty()) return
        speicher.uebernehmen(Sammlung.AUFGABEN, listOf(TodoJson.mitId(neu.id, JsonMerge.ueber(alt, felder))), emptyList())
        HeimserverAbgleich.aendern(context, Sammlung.AUFGABEN, neu.id, Art.Aendern, diff)
    }

    /**
     * Ändert die Aufgabe ausgehend vom gespeicherten Stand. So überschreibt eine verzögert
     * gespeicherte Beschreibung nicht den Stern, der inzwischen gesetzt wurde.
     */
    suspend fun aufgabeAendern(id: String, aendern: (Aufgabe) -> Aufgabe): Unit = sperre.withLock {
        val alt = speicher.roh(Sammlung.AUFGABEN, id)?.let { TodoJson.aufgabe(TodoJson.mitId(id, it)) } ?: return@withLock
        aufgabeAendern(aendern(alt))
    }

    /**
     * Erledigt setzen oder zurücknehmen, für Häkchen außerhalb der To-do-Seite (Heute-Karte, Kalender).
     * Zurücknehmen nach einem Abhaken hier macht es ganz rückgängig: Bei einer wiederkehrenden Aufgabe
     * verschwindet die erledigte Kopie, und Termin und Schritte kommen zurück.
     */
    suspend fun erledigtSetzen(id: String, erledigt: Boolean, jetzt: Instant = Instant.now(), heute: LocalDate = LocalDate.now()) {
        if (erledigt) {
            val vorher = speicher.roh(Sammlung.AUFGABEN, id)?.let { TodoJson.aufgabe(TodoJson.mitId(id, it)) } ?: return
            if (vorher.erledigt) return
            val kopie = abhaken(id, jetzt, heute, nurAbhaken = true)
            zuletzt[id] = vorher to kopie
            return
        }
        val (vorher, kopie) = zuletzt.remove(id) ?: (null to null)
        if (vorher != null && kopie != null) {
            aufgabeLoeschen(kopie)
            aufgabeAendern(id) { it.copy(faellig = vorher.faellig, schritte = vorher.schritte, erinnerung = vorher.erinnerung, erledigt = false, erledigtAm = null) }
        } else {
            aufgabeAendern(id) { if (it.erledigt) it.copy(erledigt = false, erledigtAm = null) else it }
        }
    }

    /** Holt eine Aufgabe in „Mein Tag“ von heute (nur für dieses Profil). */
    suspend fun zuMeinTag(aufgabe: String, heute: LocalDate, jetzt: Instant = Instant.now()): MeinTagEintrag {
        val e = MeinTagEintrag(AbgleichLogik.neueId(), aufgabe, heute, jetzt, speicher.meta(TodoSpeicher.ICH).orEmpty())
        val felder = TodoJson.felder(e)
        speicher.uebernehmen(Sammlung.MEIN_TAG, listOf(TodoJson.mitId(e.id, felder)), emptyList())
        HeimserverAbgleich.aendern(context, Sammlung.MEIN_TAG, e.id, Art.Anlegen, felder)
        return e
    }

    suspend fun ausMeinTag(eintrag: String) {
        speicher.uebernehmen(Sammlung.MEIN_TAG, emptyList(), listOf(eintrag))
        HeimserverAbgleich.aendern(context, Sammlung.MEIN_TAG, eintrag, Art.Loeschen)
    }

    suspend fun aufgabeLoeschen(a: Aufgabe) = aufgabeLoeschen(a.id)

    suspend fun aufgabeLoeschen(id: String) {
        speicher.uebernehmen(Sammlung.AUFGABEN, emptyList(), listOf(id))
        HeimserverAbgleich.aendern(context, Sammlung.AUFGABEN, id, Art.Loeschen)
    }
}

/** Legt neue Felder über einen gespeicherten Datensatz; Felder, die nur der Server kennt, bleiben. */
object JsonMerge {
    fun ueber(alt: kotlinx.serialization.json.JsonObject, neu: kotlinx.serialization.json.JsonObject) =
        kotlinx.serialization.json.JsonObject(alt + neu)
}
