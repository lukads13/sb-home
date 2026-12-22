package at.lukas.sbhome.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Kurzer Text des Offline-Streifens, je nach Zahl wartender Änderungen. */
fun nichtErreichbarText(wartend: Int): String = when (wartend) {
    0 -> "Offline · du arbeitest am Handy"
    1 -> "Offline · 1 Änderung wartet"
    else -> "Offline · $wartend Änderungen warten"
}

/** Wie lange „Abgeglichen“ nach einem angetippten Abgleich stehen bleibt. */
private const val ERFOLG_MS = 2_500L

/** Nach so langer Zeit ohne Ergebnis gilt ein angetippter Abgleich als vorbei (z. B. Prozess pausiert). */
private const val MANUELL_MS = 60_000L

/**
 * Hinweis zum Heimserver (Entwurf D2), bewusst ruhig. Abgleiche im Hintergrund zeigt er nicht.
 * Er zeigt nur den schmalen Streifen „Offline“, wenn der Pi nicht erreichbar war. Antippen gleicht
 * einmal ab: Solange das läuft, steht ein dünner Balken da, danach kurz „Abgeglichen“, dann nichts mehr.
 */
@Composable
fun HeimserverLeiste(
    laeuft: Boolean,
    nichtErreichbar: Boolean,
    wartend: Int,
    nochmal: () -> Unit,
    modifier: Modifier = Modifier,
    farbe: Color = Farben.Tinte,
) {
    var manuell by remember { mutableStateOf(false) }
    var gestartet by remember { mutableStateOf(false) }
    var erfolg by remember { mutableStateOf(false) }
    LaunchedEffect(laeuft, nichtErreichbar, manuell) {
        if (!manuell) return@LaunchedEffect
        when {
            laeuft -> {
                gestartet = true
                delay(MANUELL_MS)
                manuell = false
            }
            // Fertig: lief schon, oder war so schnell, dass nur „wieder erreichbar“ ankam.
            gestartet || !nichtErreichbar -> {
                erfolg = !nichtErreichbar
                gestartet = false
                manuell = false
            }
            else -> {
                // Angetippt, aber noch nicht gestartet: nicht ewig warten.
                delay(MANUELL_MS)
                manuell = false
            }
        }
    }
    LaunchedEffect(erfolg) {
        if (erfolg) {
            delay(ERFOLG_MS)
            erfolg = false
        }
    }
    when {
        manuell && (laeuft || !gestartet) ->
            LinearProgressIndicator(modifier.fillMaxWidth().height(2.dp), color = farbe, trackColor = Color.Transparent)
        erfolg -> Streifen(modifier, Farben.Verbunden.copy(alpha = 0.35f), "Abgeglichen")
        nichtErreichbar -> Streifen(
            modifier.clickable(onClickLabel = "Nochmal versuchen", role = Role.Button) {
                manuell = true
                gestartet = false
                nochmal()
            },
            Farben.Warnung.copy(alpha = 0.45f),
            nichtErreichbarText(wartend),
        )
    }
}

@Composable
private fun Streifen(modifier: Modifier, hintergrund: Color, text: String) {
    Row(
        modifier
            .fillMaxWidth()
            .background(hintergrund)
            .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(Farben.TextLeise))
        Spacer(Modifier.width(8.dp))
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = Farben.Tinte,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
