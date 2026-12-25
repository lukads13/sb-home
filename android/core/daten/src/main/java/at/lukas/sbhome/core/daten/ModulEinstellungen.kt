package at.lukas.sbhome.core.daten

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Was eine Person eingestellt hat: die Reihenfolge ihrer Laschen und was ausgeblendet ist.
 * `reihe` null = noch nie angepasst, dann gilt die Reihenfolge des Codes.
 */
data class ModulAuswahl(val reihe: List<String>? = null, val aus: Set<String> = emptySet())

/** Ergebnis für die Hülle, jeweils Modul-Ids in Anzeige-Reihenfolge. */
data class Anordnung(val laschen: List<String>, val aus: List<String>) {
    /** Modul ein- oder ausblenden. Wieder eingeblendet steht es als letzte Lasche. */
    fun anzeigen(id: String, an: Boolean): ModulAuswahl =
        if (an) ModulAuswahl(laschen - id + id, (aus - id).toSet()) else ModulAuswahl(laschen - id, (aus + id).toSet())

    /** Eine Lasche um eine Stelle nach oben (-1) oder unten (+1). */
    fun verschieben(id: String, richtung: Int): ModulAuswahl {
        val i = laschen.indexOf(id)
        val j = i + richtung
        if (i < 0 || j !in laschen.indices) return ModulAuswahl(laschen, aus.toSet())
        return ModulAuswahl(laschen.toMutableList().apply { this[i] = this[j]; this[j] = id }, aus.toSet())
    }
}

/**
 * Ordnet die eingebauten Module nach der Auswahl. `alle` ist die Reihenfolge des Codes. Was die Person
 * noch nicht eingeordnet hat, etwa ein neues Modul aus einem Update, kommt unten dazu. Das gilt auch für
 * Auswahlen aus der Zeit der unteren Leiste: Deren bis zu drei Module stehen oben, der Rest folgt.
 */
fun ModulAuswahl.anordnen(alle: List<String>): Anordnung {
    val zuerst = reihe.orEmpty().filter { it in alle }.distinct()
    val (weg, da) = (zuerst + (alle - zuerst.toSet())).partition { it in aus }
    return Anordnung(laschen = da, aus = alle.filter { it in weg })
}

/** Speichert die Auswahl am Handy, getrennt je Profil. */
class ModulEinstellungen(private val context: Context) {

    fun auswahl(profil: Profil): Flow<ModulAuswahl> = context.sbhomeEinstellungen.data.map { werte ->
        ModulAuswahl(
            reihe = werte[reiheSchluessel(profil)]?.let(::liste),
            aus = werte[ausSchluessel(profil)]?.let(::liste)?.toSet() ?: emptySet(),
        )
    }

    suspend fun speichern(profil: Profil, auswahl: ModulAuswahl) {
        context.sbhomeEinstellungen.edit {
            auswahl.reihe?.let { l -> it[reiheSchluessel(profil)] = l.joinToString(",") }
            it[ausSchluessel(profil)] = auswahl.aus.sorted().joinToString(",")
        }
    }

    /** Klebt beim Abhaken ein Sticker? Ohne Einstellung ja. */
    fun sticker(profil: Profil): Flow<Boolean> = context.sbhomeEinstellungen.data.map { it[stickerSchluessel(profil)] != false }

    suspend fun stickerSetzen(profil: Profil, an: Boolean) {
        context.sbhomeEinstellungen.edit { it[stickerSchluessel(profil)] = an }
    }

    /** Theme und Umschlag des Profils als Name; null = noch nichts gewählt. Was sie bedeuten, weiß core:ui. */
    fun aussehen(profil: Profil): Flow<Pair<String?, String?>> =
        context.sbhomeEinstellungen.data.map { it[themaSchluessel(profil)] to it[umschlagSchluessel(profil)] }

    suspend fun aussehenSetzen(profil: Profil, thema: String, umschlag: String) {
        context.sbhomeEinstellungen.edit {
            it[themaSchluessel(profil)] = thema
            it[umschlagSchluessel(profil)] = umschlag
        }
    }

    private fun themaSchluessel(p: Profil) = stringPreferencesKey("thema_${p.name}")
    private fun umschlagSchluessel(p: Profil) = stringPreferencesKey("umschlag_${p.name}")
    private fun stickerSchluessel(p: Profil) = booleanPreferencesKey("sticker_${p.name}")

    /** Heißt noch nach der früheren unteren Leiste, damit alte Einstellungen gelten. */
    private fun reiheSchluessel(p: Profil) = stringPreferencesKey("leiste_${p.name}")
    private fun ausSchluessel(p: Profil) = stringPreferencesKey("aus_${p.name}")
    private fun liste(text: String) = text.split(",").filter { it.isNotBlank() }
}
