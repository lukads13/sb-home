package at.lukas.sbhome.core.daten

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Höchstens so viele Module stehen neben Heute und Mehr in der unteren Leiste. */
const val MAX_LEISTE = 3

/**
 * Was eine Person eingestellt hat. `leiste` null = noch nie angepasst, dann gelten die Vorgaben
 * der Module. Ausgeblendete Module stehen in `aus`; alles andere landet unter Mehr.
 */
data class ModulAuswahl(val leiste: List<String>? = null, val aus: Set<String> = emptySet())

/** Ergebnis für die Hülle, jeweils Modul-Ids in Anzeige-Reihenfolge. */
data class Anordnung(val leiste: List<String>, val mehr: List<String>, val aus: List<String>) {
    private fun auswahl(neueLeiste: List<String> = leiste, neuAus: Collection<String> = aus) =
        ModulAuswahl(neueLeiste, neuAus.toSet())

    /** Modul ein- oder ausblenden. Ein ausgeblendetes Modul verlässt auch die Leiste. */
    fun anzeigen(id: String, an: Boolean): ModulAuswahl =
        if (an) auswahl(neuAus = aus - id) else auswahl(leiste - id, aus + id)

    /** In die Leiste oder nach Mehr. Ist die Leiste voll, bleibt alles, wie es ist. */
    fun inLeiste(id: String, ja: Boolean): ModulAuswahl = when {
        !ja -> auswahl(leiste - id)
        id in leiste -> auswahl()
        leiste.size >= MAX_LEISTE -> auswahl()
        else -> auswahl(leiste + id, aus - id)
    }

    /** Ein Modul der Leiste um eine Stelle nach vorn (-1) oder hinten (+1). */
    fun verschieben(id: String, richtung: Int): ModulAuswahl {
        val i = leiste.indexOf(id)
        val j = i + richtung
        if (i < 0 || j !in leiste.indices) return auswahl()
        val neu = leiste.toMutableList().apply { this[i] = this[j]; this[j] = id }
        return auswahl(neu)
    }
}

/**
 * Ordnet die eingebauten Module nach der Auswahl. `alle` ist die Reihenfolge des Codes,
 * `vorgabeLeiste` die Module, die ohne Anpassung in der Leiste stehen. Ein neues Modul aus einem
 * Update, das die Person noch nicht kennt, erscheint unter Mehr.
 */
fun ModulAuswahl.anordnen(alle: List<String>, vorgabeLeiste: Set<String>): Anordnung {
    val ausblenden = alle.filter { it in aus }
    val inLeiste = (leiste ?: alle.filter { it in vorgabeLeiste })
        .filter { it in alle && it !in aus }
        .distinct()
        .take(MAX_LEISTE)
    val mehr = alle.filter { it !in inLeiste && it !in aus }
    return Anordnung(inLeiste, mehr, ausblenden)
}

/** Speichert die Auswahl am Handy, getrennt je Profil. */
class ModulEinstellungen(private val context: Context) {

    fun auswahl(profil: Profil): Flow<ModulAuswahl> = context.sbhomeEinstellungen.data.map { werte ->
        ModulAuswahl(
            leiste = werte[leisteSchluessel(profil)]?.let(::liste),
            aus = werte[ausSchluessel(profil)]?.let(::liste)?.toSet() ?: emptySet(),
        )
    }

    suspend fun speichern(profil: Profil, auswahl: ModulAuswahl) {
        context.sbhomeEinstellungen.edit {
            auswahl.leiste?.let { l -> it[leisteSchluessel(profil)] = l.joinToString(",") }
            it[ausSchluessel(profil)] = auswahl.aus.sorted().joinToString(",")
        }
    }

    private fun leisteSchluessel(p: Profil) = stringPreferencesKey("leiste_${p.name}")
    private fun ausSchluessel(p: Profil) = stringPreferencesKey("aus_${p.name}")
    private fun liste(text: String) = text.split(",").filter { it.isNotBlank() }
}
