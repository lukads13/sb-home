package at.lukas.sbhome.core.ui

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction

/**
 * Öffnet ein anderes Modul an einer Stelle, z. B. ("todo", "aufgabe/<id>") aus dem Kalender.
 * Die Hülle setzt es; so springen Module zueinander, ohne sich zu kennen.
 */
val LocalModulOeffnen = staticCompositionLocalOf<(modul: String, ziel: String?) -> Unit> { { _, _ -> } }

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
 * Kopf jeder Seite auf dem Blatt: der Name groß, darunter optional eine leise Zeile, rechts höchstens ein
 * bis zwei häufige Aktionen und außen das Menü (drei Punkte) mit den Einträgen der Seite. Ohne Einträge
 * kein Menü. Seiten unterhalb der ersten bekommen mit [zurueck] einen Pfeil und einen kleineren Namen.
 *
 * Einstellungen stehen nicht hier, sondern für alle Module gleich oben rechts im Umschlag.
 */
@Composable
fun Kopf(
    titel: String,
    unter: String? = null,
    zurueck: (() -> Unit)? = null,
    menue: List<MenueEintrag> = emptyList(),
    /** Nur für Seiten mit eigenem Grund, z. B. Video oder dunkles Lesen. */
    grund: Color = Farben.Blatt,
    schrift: Color = Farben.Tinte,
    /** Kurzer Stand des Moduls ([Stand]); er bekommt den Platz, den der Name übrig lässt. */
    stand: (@Composable () -> Unit)? = null,
    // Zuletzt, damit Module sie als nachgestellten Block schreiben können.
    aktionen: @Composable RowScope.() -> Unit = {},
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(grund)
            .statusBarsPadding()
            .heightIn(min = if (zurueck != null) 60.dp else 72.dp)
            .padding(start = if (zurueck != null) 4.dp else 20.dp, end = 4.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides schrift) {
            if (zurueck != null) {
                IconButton(onClick = zurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") }
            }
            Column(if (stand == null) Modifier.weight(1f) else Modifier) {
                Text(
                    titel,
                    style = MaterialTheme.typography.headlineLarge.let { if (zurueck != null) it.copy(fontSize = 22.sp, lineHeight = 26.sp) else it },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
                if (unter != null) {
                    Text(
                        unter,
                        color = if (schrift == Farben.Tinte) Farben.TextLeise else schrift.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (stand != null) Box(Modifier.weight(1f).padding(start = 12.dp), contentAlignment = Alignment.CenterEnd) { stand() }
            aktionen()
            if (menue.isNotEmpty()) KopfMenue(menue)
        }
    }
}

@Composable
private fun KopfMenue(menue: List<MenueEintrag>) {
    var offen by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { offen = true }) { Icon(Symbole.Punkte, contentDescription = "Menü") }
        DropdownMenu(expanded = offen, onDismissRequest = { offen = false }, containerColor = Farben.Blatt) {
            menue.forEach { e ->
                DropdownMenuItem(
                    text = { Text(e.text, style = MaterialTheme.typography.bodyLarge, color = Farben.Tinte) },
                    onClick = { offen = false; e.aktion() },
                    trailingIcon = e.haken?.let { an -> { Checkbox(checked = an, onCheckedChange = null) } },
                    modifier = if (e.haken != null) Modifier.semantics { stateDescription = if (e.haken) "an" else "aus" } else Modifier,
                )
            }
        }
    }
}

/** Kopf einer Suche im Modul: Pfeil zum Schließen und ein Suchfeld, das gleich den Cursor hat. */
@Composable
fun SuchKopf(text: String, platzhalter: String, suchen: (String) -> Unit, schliessen: () -> Unit) {
    val fokus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (text.isEmpty()) fokus.requestFocus() }
    Row(
        Modifier
            .fillMaxWidth()
            .background(Farben.Blatt)
            .statusBarsPadding()
            .heightIn(min = 60.dp)
            .padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = schliessen) { Icon(Symbole.Zurueck, contentDescription = "Suche schließen", tint = Farben.Tinte) }
        Row(
            Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).background(Farben.Nebel).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Symbole.Lupe, contentDescription = null, tint = Farben.TextLeise, modifier = Modifier.size(18.dp))
            Box(Modifier.weight(1f).padding(start = 8.dp)) {
                if (text.isEmpty()) Text(platzhalter, color = Farben.TextLeise, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                BasicTextField(
                    value = text,
                    onValueChange = suchen,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Farben.Tinte),
                    cursorBrush = SolidColor(Farben.Tinte),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {}),
                    modifier = Modifier.fillMaxWidth().focusRequester(fokus),
                )
            }
            if (text.isNotEmpty()) TextButton(onClick = { suchen("") }) { Text("Leeren", color = Farben.TextLeise) }
        }
    }
}

/** Kurzer Stand rechts im Kopf, z. B. „Frei bis 14:30, noch 4 Stunden“; antippbar, wenn er irgendwohin führt. */
@Composable
fun Stand(text: String, unter: String, farbe: Color, oeffnen: (() -> Unit)? = null) {
    Row(
        Modifier
            .padding(end = 12.dp)
            .widthIn(max = 176.dp)
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 14.dp, bottomEnd = 14.dp))
            .background(Farben.Nebel)
            .then(if (oeffnen != null) Modifier.clickable(onClick = oeffnen) else Modifier)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(5.dp).fillMaxHeight().background(Farben.strich(farbe)))
        Column(Modifier.padding(start = 9.dp, end = 12.dp, top = 4.dp, bottom = 4.dp)) {
            Text(text, style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, lineHeight = 19.sp), color = Farben.Tinte, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(unter, style = MaterialTheme.typography.bodySmall, color = Farben.TextLeise, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
