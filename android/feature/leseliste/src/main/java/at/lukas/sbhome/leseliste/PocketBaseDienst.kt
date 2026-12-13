package at.lukas.sbhome.leseliste

import at.lukas.sbhome.core.daten.Anmeldung
import at.lukas.sbhome.core.daten.PocketBase
import at.lukas.sbhome.core.daten.Teil

/** Holt die Sammlungen der Leseliste aus PocketBase. Gesendet wird über die Warteschlange in core. */
class PocketBaseDienst(private val pb: PocketBase = PocketBase()) {

    suspend fun anmelden(konto: String, passwort: String): Anmeldung = pb.anmelden(konto, passwort)

    suspend fun alleEintraege(token: String): List<Eintrag> =
        pb.alle(token, EINTRAEGE, "id,url,titel,seite,art,kategorie,status,wiedervorlage,gespeichert") {
            LeseLogik.seiteLesen(it).let { s -> Teil(s.items, s.totalPages) }
        }

    suspend fun alleNotizen(token: String): List<Notiz> =
        pb.alle(token, NOTIZEN, "id,eintrag,zitate,gedanke") {
            LeseLogik.notizSeiteLesen(it).let { s -> Teil(s.items, s.totalPages) }
        }
}
