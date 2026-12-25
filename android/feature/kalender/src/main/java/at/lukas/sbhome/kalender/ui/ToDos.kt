package at.lukas.sbhome.kalender.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.lukas.sbhome.core.daten.ZeitEintrag
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.kalender.KalenderRaster

private fun ZeitEintrag.uhrzeitText(): String? = uhrzeit?.let { "%02d:%02d".format(it.hour, it.minute) }

private fun ZeitEintrag.beschreibung(): String =
    listOfNotNull("To-do", titel, uhrzeitText(), if (erledigt) "erledigt" else null).joinToString(", ")

/** Kleines Häkchen-Kästchen in der Farbe der Liste, gefüllt wenn erledigt. */
@Composable
private fun Haekchen(e: ZeitEintrag, groesse: Int) {
    val farbe = farbeVon(e.farbe)
    Box(
        Modifier
            .size(groesse.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(if (e.erledigt) farbe else Color.Transparent)
            .border(1.5.dp, farbe, RoundedCornerShape(3.dp)),
    )
}

/** To-do als kleines Kästchen in Tag, Woche und 2 Wochen. Erledigte durchgestrichen. */
@Composable
internal fun ToDoKaestchen(e: ZeitEintrag, antippen: (ZeitEintrag) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(Farben.Blatt)
            .border(1.dp, farbeVon(e.farbe), RoundedCornerShape(4.dp))
            .clickable { antippen(e) }
            .semantics { contentDescription = e.beschreibung() }
            .padding(horizontal = 3.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Haekchen(e, 9)
        Text(
            listOfNotNull(e.uhrzeitText(), e.titel).joinToString(" "),
            color = if (e.erledigt) Farben.TextLeise else Farben.Tinte,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight(600),
            textDecoration = if (e.erledigt) TextDecoration.LineThrough else null,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** To-do als Zeile in der Liste unter dem Monat. */
@Composable
internal fun ToDoZeile(e: ZeitEintrag, antippen: (ZeitEintrag) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable { antippen(e) }
            .semantics { contentDescription = e.beschreibung() }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(e.uhrzeitText() ?: "To-do", style = MaterialTheme.typography.titleMedium, color = Farben.Tinte, modifier = Modifier.width(64.dp))
        Box(Modifier.width(14.dp), contentAlignment = Alignment.Center) { Haekchen(e, 14) }
        Text(
            e.titel,
            style = MaterialTheme.typography.titleMedium,
            color = if (e.erledigt) Farben.TextLeise else Farben.Tinte,
            textDecoration = if (e.erledigt) TextDecoration.LineThrough else null,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Blatt von unten beim Antippen: erledigt setzen und ins Modul springen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ToDoBlatt(e: ZeitEintrag, abhaken: (Boolean) -> Unit, oeffnen: (() -> Unit)?, schliessen: () -> Unit) {
    ModalBottomSheet(onDismissRequest = schliessen, containerColor = Farben.Blatt) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                e.titel,
                style = MaterialTheme.typography.titleLarge,
                color = Farben.Tinte,
                textDecoration = if (e.erledigt) TextDecoration.LineThrough else null,
            )
            Text(
                listOfNotNull("To-do", KalenderRaster.datumLang(e.tag), e.uhrzeitText()).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = Farben.TextLeise,
            )
            if (e.abhakbar) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .toggleable(value = e.erledigt, role = Role.Checkbox) { abhaken(it) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Checkbox(
                        checked = e.erledigt,
                        onCheckedChange = null,
                        colors = CheckboxDefaults.colors(checkedColor = farbeVon(e.farbe), uncheckedColor = farbeVon(e.farbe)),
                    )
                    Text("erledigt", style = MaterialTheme.typography.titleMedium, color = Farben.Tinte)
                }
            }
            if (oeffnen != null) {
                Button(
                    onClick = oeffnen,
                    colors = ButtonDefaults.buttonColors(containerColor = Farben.Tinte),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("In To-do öffnen") }
            }
        }
    }
}
