package at.lukas.sbhome.leseliste

import android.content.Context
import at.lukas.sbhome.core.daten.Gesendet
import at.lukas.sbhome.core.daten.HeimserverKonto
import java.time.Instant

/**
 * Gleicht den Speicher am Handy mit dem Heimserver ab: zuerst wartende Änderungen senden,
 * dann den Stand des Servers holen. Ist der Pi nicht erreichbar, bleibt alles am Handy und
 * der nächste Abgleich versucht es wieder.
 */
class LeseAbgleich(context: Context) {
    private val speicher = LeseSpeicher.von(context)
    private val konto = HeimserverKonto(context)
    private val dienst = PocketBaseDienst()

    /** Liefert die Zahl der noch wartenden Änderungen; wirft, wenn der Heimserver nicht erreichbar ist. */
    suspend fun abgleichen(): Int {
        val zugang = konto.lesen() ?: return 0
        val anmeldung = dienst.anmelden(zugang.profil.konto, zugang.passwort)
        val token = anmeldung.token
        val besitzer = anmeldung.record.id

        speicher.eintraege().filter { it.offen || it.neu }.forEach { e ->
            when (dienst.eintragSenden(token, besitzer, e)) {
                Gesendet.Ok -> speicher.eintragAbgeglichen(e)
                // Gleiche Adresse gibt es am Server schon: der Server-Eintrag gilt.
                Gesendet.GibtEsSchon -> speicher.eintragErsetzen(e.id)
                Gesendet.NichtMehrDa -> speicher.eintragErsetzen(e.id)
            }
        }
        val eintragIds = speicher.eintraege().filter { !it.neu }.map { it.id }.toSet()
        speicher.notizen().filter { (it.offen || it.neu) && it.eintrag in eintragIds }.forEach { n ->
            when (dienst.notizSenden(token, besitzer, n)) {
                Gesendet.Ok -> speicher.notizAbgeglichen(n)
                Gesendet.GibtEsSchon, Gesendet.NichtMehrDa -> Unit // bleibt offen, nächster Versuch
            }
        }

        speicher.eintraegeUebernehmen(LeseLogik.eintraegeZusammenfuehren(speicher.eintraege(), dienst.alleEintraege(token)))
        speicher.notizenUebernehmen(LeseLogik.notizenZusammenfuehren(speicher.notizen(), dienst.alleNotizen(token)))
        speicher.metaSetzen(LETZTER_ABGLEICH, Instant.now().toString())
        return speicher.eintraege().count { it.offen || it.neu } + speicher.notizen().count { it.offen || it.neu }
    }

    companion object {
        const val LETZTER_ABGLEICH = "letzter_abgleich"
    }
}
