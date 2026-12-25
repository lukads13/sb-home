package at.lukas.sbhome.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import at.lukas.sbhome.core.daten.Profil
import at.lukas.sbhome.core.ui.Aussehen
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Symbole
import at.lukas.sbhome.core.ui.ThemaWahl
import at.lukas.sbhome.core.ui.UmschlagWahl
import at.lukas.sbhome.core.ui.Wahl

/** Theme und Farbe des Umschlags. Beides wirkt sofort, die Seite selbst ist die Vorschau. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AussehenBereich(profil: Profil, waehlen: (ThemaWahl, UmschlagWahl) -> Unit) {
    Column {
        Text("Aussehen", style = MaterialTheme.typography.titleMedium)
        Text("Gilt nur für ${profil.anzeige}", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise)
        FlowRow(Modifier.padding(top = 4.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemaWahl.entries.forEach { t -> Wahl(t.text, t == Aussehen.thema, Farben.TodoHell) { waehlen(t, Aussehen.umschlag) } }
        }
        // In Schwarz-Weiß ist auch der Umschlag grau.
        if (Aussehen.thema != ThemaWahl.SchwarzWeiss) {
            Text("Umschlag", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
            FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UmschlagWahl.entries.forEach { u -> Farbkreis(u, u == Aussehen.umschlag) { waehlen(Aussehen.thema, u) } }
            }
        }
    }
}

@Composable
private fun Farbkreis(u: UmschlagWahl, an: Boolean, waehlen: () -> Unit) {
    Box(
        Modifier.size(52.dp).clip(CircleShape).selectable(selected = an, role = Role.RadioButton, onClick = waehlen).semantics { contentDescription = "Umschlag ${u.name}" }
            .then(if (an) Modifier.border(3.dp, Farben.Tinte, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(40.dp).background(u.farbe, CircleShape).border(1.dp, Farben.Linie, CircleShape), contentAlignment = Alignment.Center) {
            if (an) Icon(Symbole.Ok, contentDescription = null, tint = Farben.AufDunkel, modifier = Modifier.size(22.dp))
        }
    }
}
