package at.lukas.sbhome.ui

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import at.lukas.sbhome.core.daten.Anordnung
import at.lukas.sbhome.core.daten.ModulAuswahl
import at.lukas.sbhome.core.daten.Profil
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Kopf
import at.lukas.sbhome.core.ui.SbModul
import at.lukas.sbhome.core.ui.Symbole

/** Laschen je Profil: ein- und ausblenden und in die eigene Reihenfolge bringen. */
@Composable
fun ModuleAnpassenSeite(
    modifier: Modifier,
    profil: Profil,
    module: List<SbModul>,
    anordnung: Anordnung,
    aendern: (ModulAuswahl) -> Unit,
    fertig: () -> Unit,
) {
    val nachId = module.associateBy { it.id }
    Column(modifier.fillMaxSize()) {
        Kopf("Module anordnen", zurueck = fertig)
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "So stehen die Laschen rechts, von oben nach unten. Gilt für ${profil.anzeige} auf diesem Handy, Heute ist immer da.",
                style = MaterialTheme.typography.bodyLarge,
                color = Farben.TextLeise,
            )
            anordnung.laschen.forEachIndexed { i, id ->
                nachId[id]?.let { AnpassenZeile(it, anordnung, aendern, erstes = i == 0, letztes = i == anordnung.laschen.lastIndex) }
            }
            if (anordnung.aus.isNotEmpty()) Text("Ausgeblendet", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 12.dp))
            anordnung.aus.forEach { id -> nachId[id]?.let { AnpassenZeile(it, anordnung, aendern) } }
        }
    }
}

@Composable
private fun AnpassenZeile(m: SbModul, a: Anordnung, aendern: (ModulAuswahl) -> Unit, erstes: Boolean = true, letztes: Boolean = true) {
    val an = m.id !in a.aus
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(topEnd = 13.dp, bottomEnd = 13.dp)).background(if (an) m.flaeche else Farben.Nebel),
            contentAlignment = Alignment.Center,
        ) { Icon(m.symbol, contentDescription = null, tint = if (an) Farben.AufFarbe else Farben.TextLeise, modifier = Modifier.size(23.dp)) }
        Text(
            m.titel,
            style = MaterialTheme.typography.titleMedium,
            color = if (an) Farben.Tinte else Farben.TextLeise,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 12.dp),
        )
        if (an) {
            IconButton(onClick = { aendern(a.verschieben(m.id, -1)) }, enabled = !erstes) {
                Icon(Symbole.Runter, contentDescription = "${m.titel} nach oben", modifier = Modifier.rotate(180f))
            }
            IconButton(onClick = { aendern(a.verschieben(m.id, 1)) }, enabled = !letztes) {
                Icon(Symbole.Runter, contentDescription = "${m.titel} nach unten")
            }
        }
        Switch(
            checked = an,
            onCheckedChange = { aendern(a.anzeigen(m.id, it)) },
            colors = SwitchDefaults.colors(checkedTrackColor = Farben.Tinte),
            modifier = Modifier.padding(start = 4.dp).semantics { contentDescription = "${m.titel} anzeigen" },
        )
    }
}
