package at.lukas.sbhome.kalender.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import at.lukas.sbhome.core.daten.ZeitEintrag
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Symbole
import at.lukas.sbhome.kalender.HeuteKalenderZustand
import at.lukas.sbhome.kalender.KalenderHeuteViewModel
import at.lukas.sbhome.kalender.KalenderLogik
import at.lukas.sbhome.kalender.KalenderRaster
import at.lukas.sbhome.kalender.KalenderZiel
import at.lukas.sbhome.kalender.Termin
import java.time.LocalDate

/*
 * Kalender-Bereich für „Heute“. Die Hülle baut ihn so ein:
 *   im dunklen Kopf      KalenderHeuteLinie()
 *   auf der weißen Fläche KalenderHeuteTermine(oeffne = { ziel -> Modul „kalender“ mit diesem Ziel öffnen })
 * Beide teilen sich ein ViewModel. Sprungziele: KalenderZiel.termin(…) und KalenderZiel.tag(…).
 */

private val Gedaempft = Color(0xFF8D9BB8)

/** Schmale Tageslinie von 6 bis 24 Uhr mit Pfeilen für die nächsten Tage (bis 7 voraus). Tipp aufs Datum = zurück auf heute. */
@Composable
fun KalenderHeuteLinie(vm: KalenderHeuteViewModel = viewModel()) {
    val z by vm.zustand.collectAsStateWithLifecycle()
    val tag = z.tag
    val istHeute = z.versatz == 0
    val titel = when (z.versatz) {
        0 -> "Heute, ${KalenderRaster.wochentagKurz(tag)} ${tag.dayOfMonth}. ${KalenderRaster.monat(tag)}"
        1 -> "Morgen, ${KalenderRaster.wochentagKurz(tag)} ${tag.dayOfMonth}. ${KalenderRaster.monat(tag)}"
        else -> KalenderRaster.datumLang(tag)
    }
    val termine = z.termine.filter { !it.ganztags && KalenderRaster.amTag(it, tag) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Pfeil(zurueck = true, an = z.versatz > 0) { vm.tag(-1) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                titel,
                color = Farben.Weiss,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !istHeute) { vm.zurueckAufHeute() },
            )
            BoxWithConstraints(
                Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .semantics { contentDescription = "Tageslinie, ${termine.size} Termine" },
            ) {
                val breite = maxWidth
                val jetzt = KalenderLogik.anteil(z.jetzt.toLocalTime())
                Box(Modifier.fillMaxWidth().height(2.dp).offset(y = 12.dp).background(Farben.TinteHell))
                if (istHeute) Box(Modifier.width(breite * jetzt).height(2.dp).offset(y = 12.dp).background(Gedaempft))
                termine.forEach { t ->
                    val a = KalenderLogik.anteilAm(tag, t.beginn)
                    val b = KalenderLogik.anteilAm(tag, t.ende).coerceAtLeast(a + 0.02f).coerceAtMost(1f)
                    Box(
                        Modifier
                            .offset(x = breite * a, y = 6.dp)
                            .width(breite * (b - a))
                            .height(14.dp)
                            .alpha(if (!t.ende.isAfter(z.jetzt)) 0.45f else 1f)
                            .clip(RoundedCornerShape(4.dp))
                            .background(t.grund()),
                    )
                }
                if (istHeute) Box(Modifier.offset(x = breite * jetzt - 1.dp).width(2.dp).fillMaxHeight().background(Farben.Weiss))
            }
            BoxWithConstraints(Modifier.fillMaxWidth().height(14.dp)) {
                val breite = maxWidth
                val klein = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal)
                Text("6", color = Farben.TinteGedaempft, style = klein)
                Text("12", color = Farben.TinteGedaempft, style = klein, modifier = Modifier.offset(x = breite / 3 - 6.dp))
                Text("18", color = Farben.TinteGedaempft, style = klein, modifier = Modifier.offset(x = breite * 2 / 3 - 6.dp))
                Text("24", color = Farben.TinteGedaempft, style = klein, modifier = Modifier.align(Alignment.CenterEnd))
            }
        }
        Pfeil(zurueck = false, an = z.versatz < KalenderHeuteViewModel.MAX_VORAUS) { vm.tag(1) }
    }
}

@Composable
private fun Pfeil(zurueck: Boolean, an: Boolean, klick: () -> Unit) {
    IconButton(
        onClick = klick,
        enabled = an,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = Color(0xFF24345A),
            contentColor = Farben.Weiss,
            disabledContainerColor = Color(0xFF24345A),
            disabledContentColor = Color(0xFF5B6B8C),
        ),
    ) {
        Icon(
            Symbole.Zurueck,
            contentDescription = if (zurueck) "Voriger Tag" else "Nächster Tag",
            modifier = if (zurueck) Modifier else Modifier.rotate(180f),
        )
    }
}

/**
 * Termine des gewählten Tags in einem Fenster fester Höhe, das scrollt. Ein Tipp öffnet den Termin im Modul.
 * Der Knopf „Woche“ öffnet die Schnellansicht von unten. `oeffne` bekommt ein Sprungziel für das Modul „kalender“.
 */
@Composable
fun KalenderHeuteTermine(oeffne: (String) -> Unit, vm: KalenderHeuteViewModel = viewModel()) {
    val z by vm.zustand.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        vm.neuLaden()
        onPauseOrDispose { }
    }
    val erlaubnis = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.neuLaden() }
    var wocheOffen by remember { mutableStateOf(false) }
    val todos by vm.todos.collectAsStateWithLifecycle()
    val tag = z.tag
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (z.versatz == 0) "Als Nächstes" else "Termine am ${KalenderRaster.wochentagKurz(tag)} ${tag.dayOfMonth}.",
                style = MaterialTheme.typography.titleLarge,
                color = Farben.Tinte,
                modifier = Modifier.weight(1f),
            )
            if (z.erlaubt) {
                OutlinedButton(onClick = { wocheOffen = true }, border = BorderStroke(1.5.dp, Farben.Tinte)) {
                    Text("Woche", color = Farben.Tinte, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        when {
            !z.erlaubt && !z.laedt -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Erlaube den Zugriff auf deinen Kalender, dann erscheinen hier deine Termine aus dem Google Kalender.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Farben.TextLeise,
                )
                Button(onClick = { erlaubnis.launch(Manifest.permission.READ_CALENDAR) }, colors = ButtonDefaults.buttonColors(containerColor = Farben.Tinte)) {
                    Text("Kalender freigeben")
                }
            }
            z.laedt -> Text("Termine werden geladen …", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise)
            else -> {
                HorizontalDivider(color = Farben.Linie)
                Column(Modifier.fillMaxWidth().heightIn(max = 236.dp).verticalScroll(rememberScrollState())) {
                    if (z.versatz == 0) {
                        KalenderRaster.alsNaechstesAb(z.termine, z.jetzt).forEachIndexed { i, (d, liste) ->
                            Text(
                                if (i == 0) "Heute" else "Morgen, ${KalenderRaster.wochentagKurz(d)} ${d.dayOfMonth}.",
                                style = MaterialTheme.typography.labelLarge,
                                color = Farben.TextLeise,
                                modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                            )
                            if (liste.isEmpty()) {
                                Text(
                                    if (i == 0) "Heute keine Termine mehr." else "Morgen ist frei.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Farben.TextLeise,
                                    modifier = Modifier.padding(vertical = 8.dp),
                                )
                            }
                            liste.forEach { t -> TerminZeile(t, z.jetzt) { oeffne(KalenderZiel.termin(it)) } }
                        }
                    } else {
                        val liste = KalenderRaster.heuteListe(z.termine, tag, z.jetzt)
                        if (liste.isEmpty()) Text("Keine Termine. Der Tag ist frei.", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise, modifier = Modifier.padding(vertical = 16.dp))
                        liste.forEach { t -> TerminZeile(t, z.jetzt) { oeffne(KalenderZiel.termin(it)) } }
                    }
                }
                HorizontalDivider(color = Farben.Linie)
            }
        }
    }
    if (wocheOffen) {
        WochenSchnellansicht(z, todos, vm::woche, tagOeffnen = { wocheOffen = false; oeffne(KalenderZiel.tag(it)) }) { wocheOffen = false }
    }
}

/** Woche auf einen Blick: Tage untereinander, je ein Balken von 6 bis 24 Uhr. Farbig belegt, grau schraffiert vorbei. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WochenSchnellansicht(
    z: HeuteKalenderZustand,
    todos: List<ZeitEintrag>,
    woche: (Int) -> Unit,
    tagOeffnen: (LocalDate) -> Unit,
    schliessen: () -> Unit,
) {
    val tage = z.wochenTage
    ModalBottomSheet(onDismissRequest = schliessen, containerColor = Farben.Weiss) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    (if (z.woche == 0) "Diese Woche, " else "Nächste Woche, ") + KalenderRaster.spanne(tage.first(), tage.last()),
                    style = MaterialTheme.typography.titleLarge,
                    color = Farben.Tinte,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { woche(0) }, enabled = z.woche == 1) { Icon(Symbole.Zurueck, contentDescription = "Diese Woche") }
                IconButton(onClick = { woche(1) }, enabled = z.woche == 0) { Icon(Symbole.Zurueck, contentDescription = "Nächste Woche", modifier = Modifier.rotate(180f)) }
            }
            BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 56.dp).height(16.dp)) {
                val breite = maxWidth
                val klein = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal)
                Text("6", color = Farben.TextLeise, style = klein)
                Text("12", color = Farben.TextLeise, style = klein, modifier = Modifier.offset(x = breite / 3 - 6.dp))
                Text("18", color = Farben.TextLeise, style = klein, modifier = Modifier.offset(x = breite * 2 / 3 - 6.dp))
                Text("24", color = Farben.TextLeise, style = klein, modifier = Modifier.align(Alignment.CenterEnd))
            }
            tage.forEach { d -> WochenZeile(d, z, todos, tagOeffnen) }
        }
    }
}

@Composable
private fun WochenZeile(d: LocalDate, z: HeuteKalenderZustand, todos: List<ZeitEintrag>, tagOeffnen: (LocalDate) -> Unit) {
    val heute = z.heute
    val offen = todos.count { it.tag == d && !it.erledigt }
    val info = listOfNotNull(KalenderRaster.tagInfo(z.termine, d), KalenderRaster.todoText(offen)).joinToString(" · ")
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable { tagOeffnen(d) }
            .semantics { contentDescription = "${KalenderRaster.datumLang(d)}: $info. Antippen öffnet den Tag im Kalender." }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            Modifier.width(48.dp).height(44.dp).clip(RoundedCornerShape(12.dp)).background(if (d == heute) Farben.Tinte else Color.Transparent),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            val farbe = when { d == heute -> Farben.Weiss; d < heute -> Farben.TextLeise; else -> Farben.Tinte }
            Text(KalenderRaster.wochentagKurz(d), color = farbe, style = MaterialTheme.typography.labelMedium)
            Text("${d.dayOfMonth}", color = farbe, fontWeight = FontWeight(800), fontSize = 17.sp, lineHeight = 18.sp)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            BoxWithConstraints(Modifier.fillMaxWidth().height(22.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFFEEF1F5))) {
                val breite = maxWidth
                val vorbei = when { d < heute -> 1f; d == heute -> KalenderLogik.anteil(z.jetzt.toLocalTime()); else -> 0f }
                if (vorbei > 0f) {
                    Canvas(Modifier.width(breite * vorbei).fillMaxHeight()) {
                        val abstand = 7.dp.toPx()
                        var x = -size.height
                        while (x < size.width) {
                            drawLine(Color(0xFFDCE2EA), Offset(x, size.height), Offset(x + size.height, 0f), 3.dp.toPx())
                            x += abstand
                        }
                    }
                }
                z.termine.filter { !it.ganztags && KalenderRaster.amTag(it, d) }.forEach { t: Termin ->
                    val a = KalenderLogik.anteilAm(d, t.beginn)
                    val b = KalenderLogik.anteilAm(d, t.ende).coerceAtLeast(a + 0.015f).coerceAtMost(1f)
                    Box(Modifier.offset(x = breite * a, y = 3.dp).width(breite * (b - a)).height(16.dp).clip(RoundedCornerShape(4.dp)).background(t.grund()))
                }
                Box(Modifier.offset(x = breite / 3).width(1.dp).fillMaxHeight().background(Farben.Weiss))
                Box(Modifier.offset(x = breite * 2 / 3).width(1.dp).fillMaxHeight().background(Farben.Weiss))
            }
            Text(info, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal), color = Farben.TextLeise, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    HorizontalDivider(color = Color(0xFFEEF1F5))
}

