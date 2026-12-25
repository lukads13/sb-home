package at.lukas.sbhome.todo.ui

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import at.lukas.sbhome.todo.Wann
import at.lukas.sbhome.core.ui.NeuKnopfPlatz
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Kopf
import at.lukas.sbhome.todo.SammelLogik
import at.lukas.sbhome.todo.TodoLogik
import java.time.LocalDate

/** Ansichten über alle Listen. Sie stehen als besondere Ids in `offeneListe`. */
object Sammel {
    const val MEIN_TAG = "@mein_tag"
    const val WICHTIG = "@wichtig"
    const val GEPLANT = "@geplant"
    const val SUCHE = "@suche"
}

private val MONATE = listOf("Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober", "November", "Dezember")
private val TAGE = listOf("Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag")

internal fun datumLang(d: LocalDate) = "${TAGE[d.dayOfWeek.value - 1]}, ${d.dayOfMonth}. ${MONATE[d.monthValue - 1]}"

/** Oben im Reiter „Listen“: Wichtig aus allen Listen. Mein Tag und Geplant sind eigene Reiter. */
@Composable
internal fun SammelZeilen(z: TodoZustand, vm: TodoViewModel) {
    Column(Modifier.padding(top = 8.dp)) {
        SammelZeile("★", Farben.Kalender, "Wichtig", SammelLogik.wichtig(z.stand.aufgaben, z.stand.listen).size) { vm.listeOeffnen(Sammel.WICHTIG) }
        HorizontalDivider(color = Farben.Linie, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
    }
}

@Composable
private fun SammelZeile(zeichen: String, farbe: Color, name: String, zahl: Int, oeffnen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Öffnen", onClick = oeffnen).heightIn(min = 56.dp).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).background(farbe.copy(alpha = 0.12f), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            Text(zeichen, color = farbe, style = MaterialTheme.typography.titleMedium)
        }
        Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 14.dp))
        if (zahl > 0) Text("$zahl", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise)
    }
}

/** Mein Tag: was ich mir für heute vorgenommen habe, darunter was noch dazu passt. Um Mitternacht wieder leer. */
@Composable
internal fun ColumnScope.MeinTagSeite(z: TodoZustand, vm: TodoViewModel) {
    val heute = LocalDate.now()
    val zeilen = SammelLogik.meinTag(z.stand.meinTag, z.stand.aufgaben, heute)
    val vorschlaege = SammelLogik.vorschlaege(z.stand.meinTag, z.stand.aufgaben, heute, z.ansicht.profil?.anzeige)
    val listenName = z.stand.listen.associate { it.id to it.name }

    ReiterKopf(z, vm)
    Box(Modifier.weight(1f)) {
        LazyColumn(Modifier.fillMaxSize()) {
            if (zeilen.isEmpty()) {
                item { Leer(if (z.stand.listen.isEmpty()) "Leg zuerst unter „Listen“ eine Liste an." else "Noch nichts für heute vorgenommen.") }
            } else {
                item { Geschafft(zeilen.count { it.aufgabe.erledigt }, zeilen.size) }
            }
            items(zeilen, key = { it.eintrag.id }) { zeile ->
                AufgabeZeile(
                    zeile.aufgabe, heute,
                    oeffnen = { vm.aufgabeOeffnen(zeile.aufgabe.id) },
                    abhaken = { vm.abhaken(zeile.aufgabe) },
                    loeschen = { vm.ausMeinTag(zeile.eintrag.id) },
                    unter = listenName[zeile.aufgabe.liste],
                    langDruck = "Aus Mein Tag entfernen",
                )
            }
            if (vorschlaege.isNotEmpty()) {
                item { BlattTitel("Passt heute noch dazu?") }
                items(vorschlaege, key = { "v-" + it.aufgabe.id }) { v ->
                    VorschlagZeile(v, listenName[v.aufgabe.liste], heute, oeffnen = { vm.aufgabeOeffnen(v.aufgabe.id) }) { vm.zuMeinTag(v.aufgabe.id) }
                }
            }
            item {
                Text(
                    "Mein Tag beginnt um Mitternacht neu. Was offen bleibt, wird morgen wieder vorgeschlagen.",
                    style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise,
                    // Rechts sitzt „Neu“
                    modifier = Modifier.padding(start = 20.dp, end = 92.dp, top = 20.dp, bottom = 24.dp),
                )
            }
        }
        NeueAufgabeKnopf(z, vm, Wann.Heute)
    }
    z.ansicht.zuletztErledigt?.let { ErledigtLeiste(it, vm::rueckgaengig, vm::hinweisWeg) }
}

@Composable
private fun BlattTitel(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() }.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 4.dp))
}

@Composable
private fun Geschafft(fertig: Int, alle: Int) {
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 4.dp)) {
        Text(if (fertig == alle) "Alles geschafft" else "$fertig von $alle geschafft", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(8.dp).clip(CircleShape).background(Farben.Linie)) {
            Box(Modifier.fillMaxWidth(fertig / alle.toFloat()).height(8.dp).clip(CircleShape).background(Farben.strich(Farben.TodoHell)))
        }
    }
}

@Composable
private fun VorschlagZeile(v: SammelLogik.Vorschlag, liste: String?, heute: LocalDate, oeffnen: () -> Unit, dazu: () -> Unit) {
    val info = when (v.grund) {
        SammelLogik.Grund.Ueberfaellig -> v.aufgabe.faellig?.let { "fällig " + TodoLogik.faelligText(it, heute).replaceFirstChar(Char::lowercase) }
        SammelLogik.Grund.HeuteFaellig -> "heute fällig"
        SammelLogik.Grund.Zugewiesen -> "dir zugewiesen"
        SammelLogik.Grund.VonGestern -> "von gestern"
    }
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Details", onClick = oeffnen).heightIn(min = 64.dp).padding(start = 20.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(v.aufgabe.titel, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(liste, info).joinToString(", "),
                style = MaterialTheme.typography.bodyMedium,
                color = if (v.grund == SammelLogik.Grund.Ueberfaellig) Farben.Kalender else Farben.TextLeise,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Button(
            onClick = dazu,
            colors = ButtonDefaults.buttonColors(containerColor = Farben.Nebel, contentColor = Farben.Tinte),
            contentPadding = PaddingValues(horizontal = 16.dp),
            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "${v.aufgabe.titel} für heute vormerken" },
        ) { Text("Heute") }
    }
    HorizontalDivider(color = Farben.Linie, modifier = Modifier.padding(horizontal = 20.dp))
}

/** Alle offenen Aufgaben mit Stern, aus allen Listen. */
@Composable
internal fun ColumnScope.WichtigSeite(z: TodoZustand, vm: TodoViewModel) {
    val heute = LocalDate.now()
    val aufgaben = SammelLogik.wichtig(z.stand.aufgaben, z.stand.listen)
    val listenName = z.stand.listen.associate { it.id to it.name }
    Kopf("Wichtig", "Alle Aufgaben mit Stern, aus allen Listen", { vm.listeOeffnen(null) })
    Leiste(z, vm)
    Box(Modifier.weight(1f)) {
        LazyColumn(Modifier.fillMaxSize()) {
            if (aufgaben.isEmpty()) item { Leer("Keine wichtigen Aufgaben. Setz in einer Aufgabe den Stern.") }
            items(aufgaben, key = { it.id }) { a ->
                AufgabeZeile(a, heute, { vm.aufgabeOeffnen(a.id) }, { vm.abhaken(a) }, { vm.zuMeinTag(a.id) },
                    unter = listenName[a.liste], langDruck = "Zu Mein Tag hinzufügen")
            }
        }
    }
    z.ansicht.zuletztErledigt?.let { ErledigtLeiste(it, vm::rueckgaengig, vm::hinweisWeg) }
}

/** Alle offenen Aufgaben mit Datum, nach Überfällig, Heute, Morgen und Später. */
@Composable
internal fun ColumnScope.GeplantSeite(z: TodoZustand, vm: TodoViewModel) {
    val heute = LocalDate.now()
    val gruppen = SammelLogik.geplant(z.stand.aufgaben, heute)
    val listenName = z.stand.listen.associate { it.id to it.name }
    ReiterKopf(z, vm)
    Box(Modifier.weight(1f)) {
        LazyColumn(Modifier.fillMaxSize()) {
            if (gruppen.isEmpty()) item { Leer("Keine Aufgaben mit Datum.") }
            gruppen.forEach { (zeitraum, aufgaben) ->
                item(key = zeitraum.name) {
                    Text(
                        "${zeitraum.titel}  ${aufgaben.size}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = when (zeitraum) {
                            SammelLogik.Zeitraum.Ueberfaellig -> Farben.Kalender
                            SammelLogik.Zeitraum.Heute -> Farben.Todo
                            else -> Farben.Tinte
                        },
                        modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 4.dp),
                    )
                }
                items(aufgaben, key = { it.id }) { a ->
                    AufgabeZeile(a, heute, { vm.aufgabeOeffnen(a.id) }, { vm.abhaken(a) }, { vm.zuMeinTag(a.id) },
                        unter = listenName[a.liste], langDruck = "Zu Mein Tag hinzufügen")
                }
            }
            item { Spacer(Modifier.height(NeuKnopfPlatz)) }
        }
        NeueAufgabeKnopf(z, vm, Wann.Morgen)
    }
    z.ansicht.zuletztErledigt?.let { ErledigtLeiste(it, vm::rueckgaengig, vm::hinweisWeg) }
}
