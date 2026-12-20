package at.lukas.sbhome.core.daten

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Einstellungen der Hülle (Profil, später Module je Profil). */
internal val Context.sbhomeEinstellungen by preferencesDataStore(name = "sbhome")

/**
 * Das Profil dieses Handys. Jedes Handy gehört fest einer Person; gefragt wird einmal beim
 * ersten Start. Wer schon am Heimserver angemeldet war, bekommt dessen Profil ohne Frage.
 */
class ProfilSpeicher(private val context: Context) {

    /** null = noch nicht gewählt. */
    val profil: Flow<Profil?> = context.sbhomeEinstellungen.data.map { profilAus(it[PROFIL]) }

    /** Übernimmt einmalig das Profil der Heimserver-Anmeldung, falls noch keines gewählt ist. */
    suspend fun uebernehmen() {
        if (profil.first() != null) return
        val vonAnmeldung = profilAus(context.leseEinstellungen.data.first()[PROFIL]) ?: return
        context.sbhomeEinstellungen.edit { it[PROFIL] = vonAnmeldung.name }
    }

    /**
     * Setzt das Profil. Gehört die Heimserver-Anmeldung zu einem anderen Profil, wird sie gelöscht,
     * weil sie das Konto der anderen Person ist, und mit ihr die wartenden Änderungen.
     */
    suspend fun setzen(neu: Profil) {
        val angemeldet = profilAus(context.leseEinstellungen.data.first()[PROFIL])
        if (anmeldungLoeschen(angemeldet, neu)) HeimserverSitzung.abmelden(context)
        val vorher = profil.first()
        context.sbhomeEinstellungen.edit { it[PROFIL] = neu.name }
        // Neues Profil: die Hülle fragt einmal nach dessen Passwort.
        if (vorher != null && vorher != neu) HeimserverSitzung.nochmalFragen(context)
    }

    companion object {
        fun profilAus(name: String?): Profil? = Profil.entries.firstOrNull { it.name == name }

        /** Die Anmeldung am Heimserver passt nur zum Profil, mit dem sie gemacht wurde. */
        fun anmeldungLoeschen(angemeldet: Profil?, neu: Profil): Boolean = angemeldet != null && angemeldet != neu
    }
}
