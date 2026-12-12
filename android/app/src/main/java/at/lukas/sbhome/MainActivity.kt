package at.lukas.sbhome

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import at.lukas.sbhome.ui.SbHomeApp

class MainActivity : ComponentActivity() {
    /** Ziel aus einer Benachrichtigung, zum Beispiel die Leseliste. */
    private val ziel = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ziel.value = intent?.getStringExtra(OEFFNE)
        setContent { SbHomeApp(ziel = ziel.value, zielErledigt = { ziel.value = null }) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        ziel.value = intent.getStringExtra(OEFFNE)
    }

    companion object {
        const val OEFFNE = "oeffne"
        const val LESELISTE = "leseliste"
    }
}
