package at.lukas.sbhome.kalender

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.DayOfWeek

/**
 * Speichert die Einstellungen des Kalenders am Handy. Die Kalender gehören zum Handy, darum nicht je Profil.
 * Ein Speicher für die ganze App, damit Modul und „Heute“ dieselbe Auswahl sehen.
 */
class KalenderSpeicher private constructor(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("kalender", Context.MODE_PRIVATE)
    private val _einstellungen = MutableStateFlow(lesen())
    val einstellungen: StateFlow<KalenderEinstellungen> = _einstellungen

    private fun lesen() = KalenderEinstellungen(
        aus = prefs.getStringSet("aus", emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet(),
        start = prefs.getString("start", null)?.let { n -> Ansicht.entries.firstOrNull { it.name == n } } ?: Ansicht.Woche,
        standard = prefs.getLong("standard", -1L).takeIf { it >= 0 },
        wochenbeginn = if (prefs.getString("wochenbeginn", null) == "SUNDAY") DayOfWeek.SUNDAY else DayOfWeek.MONDAY,
        todos = prefs.getBoolean("todos", true),
    )

    fun aendern(neu: (KalenderEinstellungen) -> KalenderEinstellungen) {
        val e = neu(_einstellungen.value)
        prefs.edit()
            .putStringSet("aus", e.aus.map { it.toString() }.toSet())
            .putString("start", e.start.name)
            .putLong("standard", e.standard ?: -1L)
            .putString("wochenbeginn", e.wochenbeginn.name)
            .putBoolean("todos", e.todos)
            .apply()
        _einstellungen.value = e
    }

    fun kalenderZeigen(id: Long, an: Boolean) = aendern { it.copy(aus = if (an) it.aus - id else it.aus + id) }

    companion object {
        @Volatile private var einer: KalenderSpeicher? = null

        fun von(context: Context): KalenderSpeicher =
            einer ?: synchronized(this) { einer ?: KalenderSpeicher(context).also { einer = it } }
    }
}
