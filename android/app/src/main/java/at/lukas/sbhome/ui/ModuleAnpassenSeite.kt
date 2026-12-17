package at.lukas.sbhome.ui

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
import androidx.compose.material3.FilterChip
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
import at.lukas.sbhome.core.daten.MAX_LEISTE
import at.lukas.sbhome.core.daten.ModulAuswahl
import at.lukas.sbhome.core.daten.Profil
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Kopf
import at.lukas.sbhome.core.ui.SbModul
import at.lukas.sbhome.core.ui.Symbole

/** Entwurf D3: Module je Profil ein- und ausblenden, bis zu drei in der Leiste. */
@Composable
fun ModuleAnpassenSeite(
    modifier: Modifier,
    profil: Profil,
    module: List<SbModul>,
    anordnung: Anordnung,
    aendern: (ModulAuswahl) -> Unit,
    einstellungen: (String) -> Unit,
    fertig: () -> Unit,
) {
    val nachId = module.associateBy { it.id }
    Column(modifier.fillMaxSize()) {
        Kopf("Module anpassen", zurueck = fertig)
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Gilt für ${profil.anzeige} auf diesem Handy. Heute und Mehr sind immer da.",
                style = MaterialTheme.typography.bodyLarge,
                color = Farben.TextLeise,
            )
            Text("In der Leiste (${anordnung.leiste.size} von $MAX_LEISTE)", style = MaterialTheme.typography.titleLarge)
            if (anordnung.leiste.isEmpty()) {
                Text("Noch keines. Tippe bei einem Modul auf „Leiste“.", color = Farben.TextLeise)
            }
            anordnung.leiste.forEachIndexed { i, id ->
                nachId[id]?.let { m ->
                    AnpassenZeile(m, anordnung, aendern, einstellungen, erstes = i == 0, letztes = i == anordnung.leiste.lastIndex)
                }
            }
            if (anordnung.mehr.isNotEmpty()) Text("Unter Mehr", style = MaterialTheme.typography.titleLarge)
            anordnung.mehr.forEach { id -> nachId[id]?.let { AnpassenZeile(it, anordnung, aendern, einstellungen) } }
            if (anordnung.aus.isNotEmpty()) Text("Ausgeblendet", style = MaterialTheme.typography.titleLarge)
            anordnung.aus.forEach { id -> nachId[id]?.let { AnpassenZeile(it, anordnung, aendern, einstellungen) } }
        }
    }
}

@Composable
private fun AnpassenZeile(
    m: SbModul,
    a: Anordnung,
    aendern: (ModulAuswahl) -> Unit,
    einstellungen: (String) -> Unit,
    erstes: Boolean = false,
    letztes: Boolean = false,
) {
    val an = m.id !in a.aus
    val inLeiste = m.id in a.leiste
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Farben.Nebel)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(m.symbol, contentDescription = null, tint = if (an) m.farbe else Farben.TextLeise, modifier = Modifier.size(28.dp))
            Text(
                m.titel,
                style = MaterialTheme.typography.titleMedium,
                color = if (an) Farben.Tinte else Farben.TextLeise,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = an,
                onCheckedChange = { aendern(a.anzeigen(m.id, it)) },
                colors = SwitchDefaults.colors(checkedTrackColor = Farben.Tinte),
                modifier = Modifier.semantics { contentDescription = "${m.titel} anzeigen" },
            )
        }
        if (an) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = inLeiste,
                    onClick = { aendern(a.inLeiste(m.id, !inLeiste)) },
                    enabled = inLeiste || a.leiste.size < MAX_LEISTE,
                    label = { Text(if (inLeiste) "In der Leiste" else "Leiste") },
                )
                if (!inLeiste && a.leiste.size >= MAX_LEISTE) {
                    Text("Leiste ist voll", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise)
                }
                if (m.hatEinstellungen) {
                    IconButton(onClick = { einstellungen(m.id) }) {
                        Icon(Symbole.Zahnrad, contentDescription = "Einstellungen ${m.titel}")
                    }
                }
                if (inLeiste) {
                    IconButton(onClick = { aendern(a.verschieben(m.id, -1)) }, enabled = !erstes) {
                        Icon(Symbole.Runter, contentDescription = "${m.titel} nach vorn", modifier = Modifier.rotate(180f))
                    }
                    IconButton(onClick = { aendern(a.verschieben(m.id, 1)) }, enabled = !letztes) {
                        Icon(Symbole.Runter, contentDescription = "${m.titel} nach hinten")
                    }
                }
            }
        }
    }
}
