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
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Öffnet die Einstellungen des Moduls, dessen Seite gerade zu sehen ist; null, wenn es keine hat.
 * Die Hülle setzt das, darum steht „Einstellungen“ im Menü jedes Modul-Kopfs ohne eigenes Zutun.
 */
/**
 * Öffnet ein anderes Modul an einer Stelle, z. B. ("todo", "aufgabe/<id>") aus dem Kalender.
 * Die Hülle setzt es; so springen Module zueinander, ohne sich zu kennen.
 */
val LocalModulOeffnen = staticCompositionLocalOf<(modul: String, ziel: String?) -> Unit> { { _, _ -> } }

val LocalEinstellungen = staticCompositionLocalOf<(() -> Unit)?> { null }

/**
 * Ein Eintrag im Menü (drei Punkte) eines Modul-Kopfs. `haken` = null für eine Aktion,
 * true/false für etwas zum Ein- und Ausschalten (zeigt ein Häkchen).
 */
data class MenueEintrag(
    val text: String,
    val haken: Boolean? = null,
    val aktion: () -> Unit,
)

/**
 * Schlanker dunkelblauer Seitenkopf (Entwurf D) für alle Module: eine Zeile mit optionalem
 * Zurück-Pfeil, Überschrift (darunter optional eine kleine Zeile), höchstens ein bis zwei häufige
 * Aktionen als Symbol und rechts außen das Menü (drei Punkte).
 *
 * Das Menü zeigt oben die Einträge der Seite ([menue]) und, durch eine Linie getrennt, unten die
 * festen Einträge der Hülle („Einstellungen“, wenn das Modul welche hat). Ohne Einträge kein Menü.
 */
@Composable
fun Kopf(
    titel: String,
    unter: String? = null,
    zurueck: (() -> Unit)? = null,
    menue: List<MenueEintrag> = emptyList(),
    einstellungen: (() -> Unit)? = LocalEinstellungen.current,
    // Zuletzt, damit Module sie wie bisher als nachgestellten Block schreiben können.
    aktionen: @Composable RowScope.() -> Unit = {},
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Farben.Tinte)
            .statusBarsPadding()
            .heightIn(min = 56.dp)
            .padding(start = if (zurueck != null) 4.dp else 20.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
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
        if (menue.isNotEmpty() || einstellungen != null) KopfMenue(menue, einstellungen)
    }
}

@Composable
private fun KopfMenue(menue: List<MenueEintrag>, einstellungen: (() -> Unit)?) {
    var offen by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { offen = true }) { Icon(Symbole.Punkte, contentDescription = "Menü", tint = Farben.Weiss) }
        DropdownMenu(expanded = offen, onDismissRequest = { offen = false }, containerColor = Farben.Weiss) {
            menue.forEach { e ->
                DropdownMenuItem(
                    text = { Text(e.text, style = MaterialTheme.typography.bodyLarge, color = Farben.Tinte) },
                    onClick = { offen = false; e.aktion() },
                    trailingIcon = e.haken?.let { an -> { Checkbox(checked = an, onCheckedChange = null) } },
                    modifier = if (e.haken != null) Modifier.semantics { stateDescription = if (e.haken) "an" else "aus" } else Modifier,
                )
            }
            if (einstellungen != null) {
                if (menue.isNotEmpty()) HorizontalDivider(color = Farben.Linie)
                DropdownMenuItem(
                    text = { Text("Einstellungen", style = MaterialTheme.typography.bodyLarge, color = Farben.Tinte) },
                    leadingIcon = { Icon(Symbole.Zahnrad, contentDescription = null, tint = Farben.TextLeise) },
                    onClick = { offen = false; einstellungen() },
                )
            }
        }
    }
}
