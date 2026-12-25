package at.lukas.sbhome

import at.lukas.sbhome.core.daten.SammlungAbgleicher
import at.lukas.sbhome.core.daten.PinnwandAbgleicher
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import android.content.Context
import at.lukas.sbhome.core.daten.Abgleicher
import at.lukas.sbhome.core.daten.ZeitQuelle
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Kopf
import at.lukas.sbhome.core.ui.SbModul
import at.lukas.sbhome.core.ui.Symbole
import at.lukas.sbhome.kalender.KalenderModul
import at.lukas.sbhome.leseliste.LeseAbgleich
import at.lukas.sbhome.leseliste.LeselisteModul
import at.lukas.sbhome.notizen.NotizAbgleicher
import at.lukas.sbhome.notizen.NotizModul
import at.lukas.sbhome.todo.TodoAbgleicher
import at.lukas.sbhome.todo.TodoModul
import at.lukas.sbhome.todo.TodoZeitQuelle

/**
 * Alle eingebauten Module, in der Reihenfolge ihrer Laschen, solange niemand sie umordnet.
 * Ein neues Modul ist hier eine Zeile.
 */
val alleModule: List<SbModul> = listOf(
    TodoModul,
    KalenderModul,
    NotizModul,
    LeselisteModul,
    PlatzhalterModul("fotos", "Fotos", Symbole.Bild, { Farben.Fotos }, { Farben.FotosHell }, "Die Foto-App bleibt vorerst eigenständig. Später zieht sie hier als Modul ein."),
)

/**
 * Module mit Daten am Heimserver, die beim gemeinsamen Abgleich mitmachen.
 * Ein Modul mit Offline-Speicher ist hier eine Zeile.
 */
fun alleAbgleicher(context: Context): List<Abgleicher> = listOf(
    LeseAbgleich(context),
    TodoAbgleicher(context),
    NotizAbgleicher(context),
    PinnwandAbgleicher(context),
    SammlungAbgleicher(context),
)

/**
 * Module, die Einträge mit Datum für andere anbieten (z. B. To-do für den Kalender).
 * Die Hülle meldet davon nur die an, deren Modul im Profil eingeblendet ist.
 */
fun alleZeitquellen(context: Context): List<ZeitQuelle> = listOf(
    TodoZeitQuelle(context),
)

/** Modul, das es noch nicht gibt: zeigt nur einen Hinweis. */
private class PlatzhalterModul(
    override val id: String,
    override val titel: String,
    override val symbol: ImageVector,
    private val schrift: () -> Color,
    private val grund: () -> Color,
    private val text: String,
) : SbModul {
    override val beschreibung = text
    override val farbe get() = schrift()
    override val flaeche get() = grund()

    @Composable
    override fun Seite(modifier: Modifier, ziel: String?, zurueck: () -> Unit) {
        Column(modifier.fillMaxSize()) {
            Kopf(titel)
            Text(text, style = MaterialTheme.typography.bodyLarge, color = Farben.TextLeise, modifier = Modifier.padding(20.dp))
        }
    }
}
