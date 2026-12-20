package at.lukas.sbhome.core.daten

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * Die gemeinsame Anmeldung am Heimserver für alle Module. Profil und Passwort liegen wie bisher
 * in [HeimserverKonto]; ein Token wird nicht gespeichert, weil jeder Abgleich frisch anmeldet.
 */
object HeimserverSitzung {
    private val falsch = MutableStateFlow(false)
    private val GEFRAGT = booleanPreferencesKey("heimserver_gefragt")

    fun stand(context: Context): Flow<AnmeldeStand> = combine(
        context.leseEinstellungen.data,
        context.sbhomeEinstellungen.data,
        falsch,
    ) { konto, huelle, f ->
        AnmeldeLogik.stand(
            angemeldet = ProfilSpeicher.profilAus(konto[PROFIL]),
            mitPasswort = konto[PASSWORT] != null,
            handy = ProfilSpeicher.profilAus(huelle[PROFIL]),
            falsch = f,
        )
    }

    /** Wurde nach dem Passwort schon gefragt (angemeldet oder übersprungen)? */
    fun gefragt(context: Context): Flow<Boolean> = context.sbhomeEinstellungen.data.map { it[GEFRAGT] == true }

    suspend fun ueberspringen(context: Context) {
        context.sbhomeEinstellungen.edit { it[GEFRAGT] = true }
    }

    /** Nach einem Profilwechsel soll die Hülle das Passwort des neuen Profils fragen. */
    internal suspend fun nochmalFragen(context: Context) {
        context.sbhomeEinstellungen.edit { it.remove(GEFRAGT) }
    }

    /**
     * Prüft das Passwort einmal am Pi und merkt es sich. Wirft [FalschesPasswort] oder einen
     * Netzfehler; dann bleibt alles, wie es war.
     */
    suspend fun anmelden(context: Context, profil: Profil, passwort: String) {
        PocketBase().anmelden(profil.konto, passwort)
        HeimserverKonto(context).speichern(Zugang(profil, passwort))
        context.sbhomeEinstellungen.edit { it[GEFRAGT] = true }
        falsch.value = false
        HeimserverAbgleich.einrichten(context)
        HeimserverAbgleich.bald(context)
    }

    /** Abmelden: Passwort weg, Aufträge beendet, wartende Änderungen verworfen. Module behalten ihre Daten. */
    suspend fun abmelden(context: Context) {
        HeimserverKonto(context).loeschen()
        HeimserverAbgleich.abmelden(context)
        falsch.value = false
    }

    /** Vom Abgleich: Der Pi hat das gespeicherte Passwort abgelehnt bzw. wieder angenommen. */
    internal fun passwortFalsch(ja: Boolean) {
        falsch.value = ja
    }
}
