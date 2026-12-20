package at.lukas.sbhome.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Öffnet die Anmeldung der Hülle. Die Hülle setzt es; null z. B. in Vorschauen. */
val LocalAnmelden = staticCompositionLocalOf<(() -> Unit)?> { null }

/**
 * Was ein Modul zeigt, solange das Handy nicht am Heimserver angemeldet ist: ein kurzer Hinweis
 * und der Sprung zur gemeinsamen Anmeldung. Eigene Anmeldeseiten in den Modulen braucht es nicht mehr.
 */
@Composable
fun NichtAngemeldet(
    modifier: Modifier = Modifier,
    text: String = "Für dieses Modul braucht SB Home die Anmeldung am Heimserver. Sie gilt für alle Module.",
    farbe: androidx.compose.ui.graphics.Color = Farben.Tinte,
) {
    val anmelden = LocalAnmelden.current
    Column(modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Nicht angemeldet", style = MaterialTheme.typography.titleLarge, color = Farben.Tinte)
        Text(text, style = MaterialTheme.typography.bodyLarge, color = Farben.TextLeise)
        if (anmelden != null) {
            Button(
                onClick = anmelden,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = farbe),
            ) { Text("Anmelden", style = MaterialTheme.typography.titleMedium) }
        }
    }
}

/** Schmaler Streifen wie „Offline“: Der Pi nimmt das gespeicherte Passwort nicht mehr an. */
@Composable
fun PasswortFalschStreifen(modifier: Modifier = Modifier) {
    val anmelden = LocalAnmelden.current
    Row(
        modifier
            .fillMaxWidth()
            .background(Farben.Warnung.copy(alpha = 0.45f))
            .then(if (anmelden != null) Modifier.clickable(onClickLabel = "Passwort eingeben", role = Role.Button, onClick = anmelden) else Modifier)
            .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(Farben.TextLeise))
        Spacer(Modifier.width(8.dp))
        Text(
            "Heimserver lehnt das Passwort ab · neu eingeben",
            style = MaterialTheme.typography.labelSmall,
            color = Farben.Tinte,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
