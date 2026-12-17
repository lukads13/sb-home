package at.lukas.sbhome.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Öffnet die Einstellungen des Moduls, dessen Seite gerade zu sehen ist; null, wenn es keine hat.
 * Die Hülle setzt das, darum zeigt jeder [Kopf] eines Moduls das Zahnrad ohne eigenes Zutun.
 */
val LocalEinstellungen = staticCompositionLocalOf<(() -> Unit)?> { null }

/**
 * Schlanker dunkelblauer Seitenkopf (Entwurf D) für alle Module: eine Zeile mit optionalem
 * Zurück-Pfeil, Überschrift (darunter optional eine kleine Zeile), Aktionen und rechts außen das
 * Zahnrad für die Einstellungen des Moduls, wenn es welche hat.
 */
@Composable
fun Kopf(
    titel: String,
    unter: String? = null,
    zurueck: (() -> Unit)? = null,
    aktionen: @Composable RowScope.() -> Unit = {},
    einstellungen: (() -> Unit)? = LocalEinstellungen.current,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Farben.Tinte)
            .statusBarsPadding()
            .heightIn(min = 56.dp)
            .padding(start = if (zurueck != null) 4.dp else 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (zurueck != null) {
            IconButton(onClick = zurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück", tint = Farben.Weiss) }
            Spacer(Modifier.width(4.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                titel,
                color = Farben.Weiss,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            if (unter != null) {
                Text(unter, color = Farben.TinteGedaempft, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        aktionen()
        if (einstellungen != null) {
            IconButton(onClick = einstellungen) { Icon(Symbole.Zahnrad, contentDescription = "Einstellungen", tint = Farben.Weiss) }
        }
    }
}
