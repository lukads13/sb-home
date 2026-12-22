package at.lukas.sbhome.leseliste

import android.content.Context
import at.lukas.sbhome.core.daten.AbgleichLogik
import at.lukas.sbhome.core.daten.Abgleicher
import at.lukas.sbhome.core.daten.Aenderung
import at.lukas.sbhome.core.daten.Art
import at.lukas.sbhome.core.daten.Gesendet
import at.lukas.sbhome.core.daten.HeimserverAbgleich
import at.lukas.sbhome.core.daten.Sitzung
import at.lukas.sbhome.core.daten.Warteschlange
import java.time.Instant

/** Die Sammlungen der Leseliste in PocketBase. */
const val EINTRAEGE = "lese_eintraege"
const val NOTIZEN = "lese_notizen"

/** Merkzettel im Speicher: PocketBase-Id des angemeldeten Kontos, für neue Datensätze. */
private const val BESITZER = "besitzer"

/**
 * Die Leseliste im gemeinsamen Abgleich. Gesendet wird zentral aus der [Warteschlange];
 * hier wird der Stand des Servers geholt und mit dem Speicher am Handy zusammengeführt.
 */
class LeseAbgleich(context: Context) : Abgleicher {
    private val app = context.applicationContext
    private val speicher = LeseSpeicher.von(app)

    override val sammlungen = setOf(EINTRAEGE, NOTIZEN)

    override suspend fun abgelehnt(aenderung: Aenderung, ergebnis: Gesendet) {
        // Gleiche Adresse unter anderer Id oder am Server gelöscht: der Server-Stand gilt.
        when (aenderung.sammlung) {
            EINTRAEGE -> speicher.eintragErsetzen(aenderung.id)
            NOTIZEN -> speicher.notizEntfernen(aenderung.id)
        }
    }

    override suspend fun holen(sitzung: Sitzung, wartend: Map<String, Set<String>>) {
        // Nachreichen nur, solange der Besitzer unbekannt war (erste Anmeldung, Zeit vor dem gemeinsamen
        // Abgleich). Danach landet jede Änderung sofort in der Warteschlange. Gerade gesendete Einträge
        // tragen bis zum Holen noch offen = true; würde man sie hier wieder ablegen, gliche das Handy
        // ohne Ende ab.
        val nachgereicht = if (speicher.meta(BESITZER) == null) nachreichen(sitzung.besitzer) else emptyMap()
        speicher.metaSetzen(BESITZER, sitzung.besitzer)
        val wartendE = wartend[EINTRAEGE].orEmpty() + nachgereicht[EINTRAEGE].orEmpty()
        val wartendN = wartend[NOTIZEN].orEmpty() + nachgereicht[NOTIZEN].orEmpty()

        val dienst = PocketBaseDienst(sitzung.pb)
        val eintraege = dienst.alleEintraege(sitzung.token)
        speicher.eintraegeUebernehmen(AbgleichLogik.zusammenfuehren(speicher.eintraege().map { it.id }, eintraege, { it.id }, wartendE))
        val notizen = dienst.alleNotizen(sitzung.token)
        speicher.notizenUebernehmen(AbgleichLogik.zusammenfuehren(speicher.notizen().map { it.id }, notizen, { it.id }, wartendN))
        speicher.metaSetzen(LETZTER_ABGLEICH, Instant.now().toString())

        if (nachgereicht.values.any { it.isNotEmpty() }) HeimserverAbgleich.bald(app)
    }

    /**
     * Änderungen am Handy, die noch nicht in der Warteschlange stehen: aus der Zeit vor dem gemeinsamen
     * Abgleich, oder entstanden, bevor der Besitzer bekannt war. Sie kommen einmal hinein.
     */
    private suspend fun nachreichen(besitzer: String): Map<String, Set<String>> {
        val schlange = Warteschlange.von(app)
        val schonE = schlange.wartend(EINTRAEGE)
        val schonN = schlange.wartend(NOTIZEN)
        val e = speicher.eintraege().filter { (it.neu || it.offen) && it.id !in schonE }
        e.forEach { schlange.ablegen(EINTRAEGE, it.id, if (it.neu) Art.Anlegen else Art.Aendern, LeseLogik.eintragFelder(it, besitzer)) }
        val n = speicher.notizen().filter { (it.neu || it.offen) && it.id !in schonN }
        n.forEach { schlange.ablegen(NOTIZEN, it.id, if (it.neu) Art.Anlegen else Art.Aendern, LeseLogik.notizFelder(it, besitzer)) }
        return mapOf(EINTRAEGE to e.map { it.id }.toSet(), NOTIZEN to n.map { it.id }.toSet())
    }

    override suspend fun nachAbgleich(wlan: Boolean) {
        if (wlan) artikelVorab()
    }

    /** Im WLAN Artikel für „Neu“ und „Wiedervorlage“ vorab holen, damit sie offline lesbar sind. */
    private suspend fun artikelVorab() {
        val schon = speicher.artikelIds()
        val leser = ArtikelLeser()
        speicher.eintraege()
            .filter { it.status in setOf(Status.Neu.text, Status.Wiedervorlage.text) && it.id !in schon && LeseLogik.bereichVon(it) == Bereich.Lesen && !LeseLogik.istVideo(it.url) }
            .sortedByDescending { it.gespeichert }
            .take(30)
            .forEach { e -> runCatching { speicher.artikelSpeichern(e.id, leser.holen(e.url)) } }
    }

    companion object {
        const val LETZTER_ABGLEICH = "letzter_abgleich"

        /** Speichert einen Eintrag am Handy und legt die Änderung für den Heimserver ab. */
        suspend fun eintragAendern(context: Context, e: Eintrag) {
            val speicher = LeseSpeicher.von(context)
            speicher.eintragAendern(e)
            val besitzer = speicher.meta(BESITZER)
            if (besitzer == null) HeimserverAbgleich.bald(context) // wird beim Abgleich nachgereicht
            else HeimserverAbgleich.aendern(context, EINTRAEGE, e.id, if (e.neu) Art.Anlegen else Art.Aendern, LeseLogik.eintragFelder(e, besitzer))
        }

        /** Löscht einen Eintrag am Handy und, beim nächsten Abgleich, am Heimserver (erst die Notiz, dann den Eintrag). */
        suspend fun eintragLoeschen(context: Context, e: Eintrag) {
            val notiz = LeseSpeicher.von(context).eintragLoeschen(e.id)
            if (notiz != null) HeimserverAbgleich.aendern(context, NOTIZEN, notiz, Art.Loeschen)
            HeimserverAbgleich.aendern(context, EINTRAEGE, e.id, Art.Loeschen)
        }

        suspend fun notizAendern(context: Context, n: Notiz) {
            val speicher = LeseSpeicher.von(context)
            speicher.notizAendern(n)
            val besitzer = speicher.meta(BESITZER)
            if (besitzer == null) HeimserverAbgleich.bald(context)
            else HeimserverAbgleich.aendern(context, NOTIZEN, n.id, if (n.neu) Art.Anlegen else Art.Aendern, LeseLogik.notizFelder(n, besitzer))
        }
    }
}
