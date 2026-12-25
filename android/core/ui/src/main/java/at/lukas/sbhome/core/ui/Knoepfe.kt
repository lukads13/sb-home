package at.lukas.sbhome.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** So viel Platz braucht eine Liste am Ende, damit [NeuKnopf] die letzte Zeile nicht verdeckt. */
val NeuKnopfPlatz = 92.dp

/** „Neu“ in jedem Modul an derselben Stelle: rund, in der Farbe des Moduls, rechts unten auf dem Blatt. */
@Composable
fun BoxScope.NeuKnopf(was: String, flaeche: Color, neu: () -> Unit) {
    FloatingActionButton(
        onClick = neu,
        shape = CircleShape,
        containerColor = flaeche,
        contentColor = Farben.Tinte,
        modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp).size(60.dp),
    ) { Icon(Symbole.Plus, contentDescription = was, modifier = Modifier.size(28.dp)) }
}

/** Eine Wahl unter mehreren, z. B. ein Filter. Die gewählte trägt die Farbe des Moduls. */
@Composable
fun Wahl(text: String, an: Boolean, flaeche: Color, modifier: Modifier = Modifier, waehlen: () -> Unit) {
    Box(
        modifier.heightIn(min = 48.dp).selectable(selected = an, role = Role.RadioButton, onClick = waehlen).padding(vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.heightIn(min = 40.dp).clip(CircleShape).background(if (an) flaeche else Farben.Weiss)
                .then(if (an) Modifier else Modifier.border(1.5.dp, Farben.Linie, CircleShape)).padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) { Text(text, style = MaterialTheme.typography.labelLarge, color = Farben.Tinte, maxLines = 1) }
    }
}

/** Was die Lupe oben im Umschlag öffnet; null blendet sie aus. */
class SucheZugang {
    var oeffnen by mutableStateOf<(() -> Unit)?>(null)
}

/** Die Hülle setzt es und zeigt die Lupe. */
val LocalSuche = staticCompositionLocalOf { SucheZugang() }

/** Meldet die Suche der gezeigten Seite an, damit die Lupe in jedem Modul am selben Platz sitzt. */
@Composable
fun SucheAnbieten(oeffnen: () -> Unit) {
    val zugang = LocalSuche.current
    val jetzt by rememberUpdatedState(oeffnen)
    DisposableEffect(zugang) {
        val meine = { jetzt() }
        zugang.oeffnen = meine
        onDispose { if (zugang.oeffnen === meine) zugang.oeffnen = null }
    }
}
