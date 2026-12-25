package at.lukas.sbhome

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import at.lukas.sbhome.core.ui.ZIEL_MODUL
import at.lukas.sbhome.core.ui.ZIEL_SEITE
import at.lukas.sbhome.ui.SbHomeApp
import at.lukas.sbhome.ui.Ziel

class MainActivity : ComponentActivity() {
    /** Ziel aus einer Benachrichtigung, zum Beispiel die Wiedervorlage der Leseliste. */
    private val ziel = mutableStateOf<Ziel?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Oben liegt der dunkle Umschlag, unten das Blatt; dessen Symbole stellt das Theme ein.
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT))
        ziel.value = zielAus(intent)
        setContent { SbHomeApp(ziel = ziel.value, zielErledigt = { ziel.value = null }) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        ziel.value = zielAus(intent)
    }

    private fun zielAus(intent: Intent?): Ziel? =
        intent?.getStringExtra(ZIEL_MODUL)?.let { Ziel(it, intent.getStringExtra(ZIEL_SEITE)) }
}
