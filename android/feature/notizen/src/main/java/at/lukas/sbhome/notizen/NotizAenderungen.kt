package at.lukas.sbhome.notizen

import android.content.Context
import at.lukas.sbhome.core.daten.AbgleichLogik
import at.lukas.sbhome.core.daten.Art
import at.lukas.sbhome.core.daten.HeimserverAbgleich
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import java.time.Instant

/**
 * Alle Änderungen an Notizen laufen hier durch: zuerst in den Speicher am Handy (sofort sichtbar, auch
 * offline), dann in die Warteschlange für den Heimserver. Eine begonnene Änderung wird fertig gespeichert,
 * auch wenn die Seite inzwischen zu ist.
 */
class NotizAenderungen(private val context: Context) {
    private val speicher = NotizSpeicher.von(context)

    suspend fun anlegen(n: Notiz): Notiz = gesperrt { ablegen(n) }

    private suspend fun ablegen(n: Notiz): Notiz {
        val neu = n.copy(besitzer = speicher.meta(NotizSpeicher.ICH).orEmpty())
        val felder = NotizJson.felder(neu)
        speicher.vomHandy(Sammlung.NOTIZEN, listOf(NotizJson.mitId(n.id, felder)))
        val senden = JsonObject(felder + NotizJson.geraet(speicher.geraet()))
        HeimserverAbgleich.aendern(context, Sammlung.NOTIZEN, n.id, Art.Anlegen, senden)
        return neu
    }

    /**
     * Ändert die Notiz ausgehend vom gespeicherten Stand und schickt nur die geänderten Felder.
     * [basis] ist die Fassung, aus der ein geänderter Text entstand (Vorgabe: die gespeicherte).
     * Liefert false, wenn es die Notiz nicht mehr gibt.
     */
    suspend fun aendern(id: String, basis: Int? = null, aendern: (Notiz) -> Notiz): Boolean =
        gesperrt { umsetzen(id, basis, aendern) }

    private suspend fun umsetzen(id: String, basis: Int?, aendern: (Notiz) -> Notiz): Boolean {
        val roh = speicher.roh(Sammlung.NOTIZEN, id) ?: return false
        val alt = NotizJson.notiz(roh) ?: return false
        val felder = NotizJson.felder(aendern(alt))
        val diff = NotizJson.unterschied(roh, felder)
        if (diff.isEmpty()) return true
        speicher.vomHandy(Sammlung.NOTIZEN, listOf(NotizJson.mitId(id, JsonObject(roh + felder))))
        HeimserverAbgleich.aendern(
            context, Sammlung.NOTIZEN, id, Art.Aendern, NotizJson.zuSenden(diff, basis ?: alt.fassung, speicher.geraet()),
        )
        return true
    }

    /**
     * Neuer Titel oder Text aus dem Editor. Gibt es die Notiz am Handy nicht (noch nicht angelegt oder am
     * Heimserver inzwischen verschwunden), entsteht sie aus [vorlage], damit nichts Getipptes verloren geht.
     */
    suspend fun schreiben(vorlage: Notiz, titel: String, text: String, basis: Int, jetzt: Instant = Instant.now()): Unit = gesperrt {
        val da = umsetzen(vorlage.id, basis) { n ->
            if (n.titel == titel && n.text == text) n else n.copy(titel = titel, text = text, geaendertAm = jetzt)
        }
        if (!da && (titel + text).isNotBlank()) ablegen(vorlage.copy(titel = titel, text = text, geaendertAm = jetzt))
    }

    /** Eine neue Notiz, aus der wieder alles gelöscht wurde. Prüft erst, wenn laufendes Speichern fertig ist. */
    suspend fun entfernenFallsLeer(id: String): Unit = gesperrt {
        val n = speicher.roh(Sammlung.NOTIZEN, id)?.let(NotizJson::notiz)
        if (n != null && (n.titel + n.text).isBlank()) weg(id)
    }

    /** Endgültig, ohne Papierkorb. */
    suspend fun entfernen(id: String): Unit = gesperrt { weg(id) }

    private suspend fun weg(id: String) {
        speicher.vomHandy(Sammlung.NOTIZEN, emptyList(), listOf(id))
        HeimserverAbgleich.aendern(context, Sammlung.NOTIZEN, id, Art.Loeschen)
    }

    // --- Labels ---

    /** Legt ein Label an; gibt es den Namen schon, liefert es das vorhandene. */
    suspend fun labelAnlegen(name: String, geteilt: Boolean): Label = gesperrt {
        SuchLogik.mitName(speicher.stand.value.labels, name) ?: run {
            val l = Label(AbgleichLogik.neueId(), speicher.meta(NotizSpeicher.ICH).orEmpty(), name.trim(), geteilt)
            val felder = NotizJson.felder(l)
            speicher.vomHandy(Sammlung.LABELS, listOf(NotizJson.mitId(l.id, felder)))
            HeimserverAbgleich.aendern(context, Sammlung.LABELS, l.id, Art.Anlegen, felder)
            l
        }
    }

    suspend fun labelAendern(l: Label): Unit = gesperrt {
        val roh = speicher.roh(Sammlung.LABELS, l.id) ?: return@gesperrt
        val felder = NotizJson.felder(l)
        val diff = NotizJson.unterschied(roh, felder)
        if (diff.isEmpty()) return@gesperrt
        speicher.vomHandy(Sammlung.LABELS, listOf(NotizJson.mitId(l.id, JsonObject(roh + felder))))
        HeimserverAbgleich.aendern(context, Sammlung.LABELS, l.id, Art.Aendern, diff)
    }

    /** Die Notizen bleiben unberührt; eine Id ohne Label zeigt niemand an. */
    suspend fun labelLoeschen(id: String): Unit = gesperrt {
        speicher.vomHandy(Sammlung.LABELS, emptyList(), listOf(id))
        HeimserverAbgleich.aendern(context, Sammlung.LABELS, id, Art.Loeschen)
    }

    private suspend fun <T> gesperrt(block: suspend () -> T): T = withContext(NonCancellable) { sperre.withLock { block() } }

    companion object {
        /** Eine für alle: Seite, Schnellnotiz und Abgleich ändern denselben Speicher. */
        private val sperre = Mutex()

        /**
         * Zum Speichern, wenn die Seite schon zugeht. Einer nach dem anderen, damit ein älterer Text
         * keinen neueren überholt.
         */
        internal val hintergrund = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    }
}
