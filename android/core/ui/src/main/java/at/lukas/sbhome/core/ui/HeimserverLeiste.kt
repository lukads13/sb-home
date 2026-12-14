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

/**
 * Abgleich mit dem Heimserver (Entwurf D2), bewusst unauffällig: ein dünner Ladebalken, solange er
 * läuft, und ein schmaler Streifen „Offline“, wenn der Pi nicht erreichbar war. Antippen versucht es
 * nochmal. Sonst nichts.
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
        laeuft -> LinearProgressIndicator(modifier.fillMaxWidth().height(2.dp), color = farbe, trackColor = Color.Transparent)
        nichtErreichbar -> Row(
            modifier
                .fillMaxWidth()
                .background(Farben.Warnung.copy(alpha = 0.45f))
                .clickable(onClickLabel = "Nochmal versuchen", role = Role.Button, onClick = nochmal)
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(Farben.TextLeise))
            Spacer(Modifier.width(8.dp))
            Text(
                nichtErreichbarText(wartend),
                style = MaterialTheme.typography.labelSmall,
                color = Farben.Tinte,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
