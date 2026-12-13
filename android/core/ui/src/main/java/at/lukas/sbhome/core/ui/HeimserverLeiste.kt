package at.lukas.sbhome.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Text der Leiste aus Entwurf D2, je nach Zahl wartender Änderungen. */
fun nichtErreichbarText(wartend: Int): String = when (wartend) {
    0 -> "Heimserver nicht erreichbar. Du arbeitest mit dem Stand am Handy."
    1 -> "Heimserver nicht erreichbar. 1 Änderung wird später abgeglichen."
    else -> "Heimserver nicht erreichbar. $wartend Änderungen werden später abgeglichen."
}

/**
 * Leiste für den Abgleich mit dem Heimserver (Entwurf D2): ein Ladebalken, solange er läuft,
 * und ein gelber Hinweis mit „Nochmal“, wenn der Pi nicht erreichbar war. Sonst nichts.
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
    when {
        laeuft -> LinearProgressIndicator(modifier.fillMaxWidth(), color = farbe)
        nichtErreichbar -> Row(
            modifier.fillMaxWidth().background(Farben.Warnung).padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(nichtErreichbarText(wartend), style = MaterialTheme.typography.bodyMedium, color = Farben.Tinte, modifier = Modifier.weight(1f))
            TextButton(onClick = nochmal) { Text("Nochmal", color = Farben.Tinte) }
        }
    }
}
