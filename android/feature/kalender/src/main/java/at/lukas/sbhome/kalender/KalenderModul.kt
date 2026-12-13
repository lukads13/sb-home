package at.lukas.sbhome.kalender

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Kopf
import at.lukas.sbhome.core.ui.Platz
import at.lukas.sbhome.core.ui.SbModul
import at.lukas.sbhome.core.ui.Symbole

/**
 * Anmeldung des Moduls Kalender bei der Hülle. Die Termine auf „Heute“ zeigt vorerst die Hülle selbst
 * (Tageslinie) mit [KalenderQuelle]; eine eigene Wochenansicht folgt hier.
 */
object KalenderModul : SbModul {
    override val id = "kalender"
    override val titel = "Kalender"
    override val beschreibung = "Termine aus dem Google Kalender"
    override val symbol = Symbole.Kalender
    override val farbe = Farben.Kalender
    override val platz = Platz.Leiste

    @Composable
    override fun Seite(modifier: Modifier, ziel: String?, zurueck: () -> Unit) {
        Column(modifier.fillMaxSize()) {
            Kopf(titel)
            Text(
                "Die Wochenansicht folgt. Die nächsten Termine stehen schon auf „Heute“.",
                style = MaterialTheme.typography.bodyLarge,
                color = Farben.TextLeise,
                modifier = Modifier.padding(20.dp),
            )
        }
    }
}
