package at.lukas.sbhome.kalender.ui

import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.time.ZonedDateTime
import at.lukas.sbhome.core.ui.Welle
import at.lukas.sbhome.core.ui.Stand
import at.lukas.sbhome.core.ui.SonneMitGesicht
import at.lukas.sbhome.core.ui.Gabarito
import androidx.lifecycle.lifecycleScope
import androidx.compose.ui.semantics.heading
import androidx.compose.material3.TextButton
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import at.lukas.sbhome.core.ui.Kopf
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
 * Der Kalender auf „Heute“. Die Hülle setzt die drei Teile auf das Blatt, sie teilen sich ein ViewModel:
 *   im Kopf    KalenderHeuteStand()   „Frei bis 14:30“
 *   oben       KalenderHeuteTag()     die Termine von heute, dazwischen die Sonne mit der Uhrzeit
 *   unten      KalenderHeuteMorgen()  die Termine von morgen und die Wochen-Schnellansicht
 * `oeffne` bekommt ein Sprungziel für das Modul „kalender“: KalenderZiel.termin(…) oder KalenderZiel.tag(…).
 */

/** Kurzer Stand des Tages im Kopf von „Heute“. */
@Composable
fun KalenderHeuteStand(oeffne: (String) -> Unit, vm: KalenderHeuteViewModel = viewModel()) {
    val z by vm.zustand.collectAsStateWithLifecycle()
    if (!z.erlaubt) return
    val (text, unter) = KalenderLogik.stand(z.termine, z.jetzt)
    Stand(text, unter, Farben.KalenderHell) { oeffne(KalenderZiel.tag(z.heute)) }
}

/** Die Termine von heute: ganztägige zuerst, dann was vorbei ist, die Sonne, was noch kommt. */
@Composable
fun KalenderHeuteTag(oeffne: (String) -> Unit, vm: KalenderHeuteViewModel = viewModel()) {
    val z by vm.zustand.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        vm.neuLaden()
        // Nur solange die Seite zu sehen ist: zu jeder vollen Minute die Uhr weiterstellen.
        val takt = lifecycleScope.launch {
            while (true) {
                delay(60_000L - System.currentTimeMillis() % 60_000L)
                vm.uhr()
            }
        }
        onPauseOrDispose { takt.cancel() }
    }
    val erlaubnis = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.neuLaden() }
    val blatt = KalenderRaster.tagesblatt(z.termine, z.jetzt)
    val termin: (Termin) -> Unit = { oeffne(KalenderZiel.termin(it)) }
    Column {
        blatt.ganztags.forEach { TagesZeile(it, z.jetzt, termin) }
        blatt.vorbei.forEach { TagesZeile(it, z.jetzt, termin) }
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SonneMitGesicht()
            Text("jetzt ${KalenderRaster.uhrzeit(z.jetzt)}", style = MaterialTheme.typography.titleMedium, fontFamily = Gabarito, color = Farben.Tinte)
            Welle(Farben.strich(Farben.TodoHell), Modifier.weight(1f))
        }
        blatt.kommt.forEach { TagesZeile(it, z.jetzt, termin) }
        when {
            !z.erlaubt && !z.laedt -> Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Erlaube den Zugriff auf deinen Kalender, dann erscheinen hier deine Termine aus dem Google Kalender.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Farben.TextLeise,
                )
                Button(onClick = { erlaubnis.launch(Manifest.permission.READ_CALENDAR) }, colors = ButtonDefaults.buttonColors(containerColor = Farben.Tinte)) {
                    Text("Kalender freigeben")
                }
            }
            z.erlaubt && blatt.kommt.isEmpty() -> Text(
                "Heute keine Termine mehr.",
                style = MaterialTheme.typography.bodyMedium,
                color = Farben.TextLeise,
                modifier = Modifier.padding(start = ZeitSpalte, top = 4.dp),
            )
        }
    }
}

/** Die Termine von morgen; „Woche“ öffnet die Schnellansicht von unten. */
@Composable
fun KalenderHeuteMorgen(oeffne: (String) -> Unit, vm: KalenderHeuteViewModel = viewModel()) {
    val z by vm.zustand.collectAsStateWithLifecycle()
    if (!z.erlaubt) return
    val todos by vm.todos.collectAsStateWithLifecycle()
    var wocheOffen by remember { mutableStateOf(false) }
    val morgen = z.heute.plusDays(1)
    val termine = KalenderRaster.termineAm(z.termine, morgen)
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Morgen", style = MaterialTheme.typography.titleLarge, color = Farben.Tinte, modifier = Modifier.semantics { heading() })
            Text(
                "${KalenderRaster.wochentagKurz(morgen)} ${morgen.dayOfMonth}.",
                style = MaterialTheme.typography.bodyMedium,
                color = Farben.TextLeise,
                modifier = Modifier.padding(start = 9.dp).weight(1f),
            )
            TextButton(onClick = { wocheOffen = true }) { Text("Ganze Woche", color = Farben.Tinte) }
        }
        if (termine.isEmpty()) Text("Morgen ist frei.", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise)
        termine.forEach { t -> TagesZeile(t, z.jetzt) { oeffne(KalenderZiel.termin(it)) } }
    }
    if (wocheOffen) {
        WochenSchnellansicht(z, todos, vm::woche, tagOeffnen = { wocheOffen = false; oeffne(KalenderZiel.tag(it)) }) { wocheOffen = false }
    }
}

/** Breite der Uhrzeit links; darunter beginnt auf „Heute“ jeder Text an derselben Kante. */
private val ZeitSpalte = 56.dp

/** Ein Termin auf dem Blatt: Uhrzeit, Titel, darunter der Ort. Was vorbei ist, tritt zurück. */
@Composable
private fun TagesZeile(t: Termin, jetzt: ZonedDateTime, oeffne: (Termin) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .alpha(if (!t.ganztags && !t.ende.isAfter(jetzt)) 0.6f else 1f)
            .clickable { oeffne(t) }
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (t.ganztags) {
            Text("ganztags", style = MaterialTheme.typography.labelMedium, color = Farben.TextLeise, modifier = Modifier.width(ZeitSpalte))
        } else {
            Text(KalenderRaster.uhrzeit(t.beginn), style = MaterialTheme.typography.titleMedium, fontFamily = Gabarito, color = Farben.Tinte, modifier = Modifier.width(ZeitSpalte))
        }
        Column(Modifier.weight(1f)) {
            Text(t.titel, style = MaterialTheme.typography.titleMedium, color = Farben.Tinte, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (t.ort.isNotBlank()) Text(t.ort, style = MaterialTheme.typography.bodySmall, color = Farben.TextLeise, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        // Die Farbe aus Google, damit man den Kalender erkennt
        Box(Modifier.padding(start = 8.dp).size(10.dp).clip(CircleShape).background(t.grund()))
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
    ModalBottomSheet(onDismissRequest = schliessen, containerColor = Farben.Blatt) {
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
            val farbe = when { d == heute -> Farben.Blatt; d < heute -> Farben.TextLeise; else -> Farben.Tinte }
            Text(KalenderRaster.wochentagKurz(d), color = farbe, style = MaterialTheme.typography.labelMedium)
            Text("${d.dayOfMonth}", color = farbe, fontWeight = FontWeight(800), fontSize = 17.sp, lineHeight = 18.sp)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            BoxWithConstraints(Modifier.fillMaxWidth().height(22.dp).clip(RoundedCornerShape(6.dp)).background(Farben.Nebel)) {
                val breite = maxWidth
                val vorbei = when { d < heute -> 1f; d == heute -> KalenderLogik.anteil(z.jetzt.toLocalTime()); else -> 0f }
                if (vorbei > 0f) {
                    Canvas(Modifier.width(breite * vorbei).fillMaxHeight()) {
                        val abstand = 7.dp.toPx()
                        var x = -size.height
                        while (x < size.width) {
                            drawLine(Farben.Linie, Offset(x, size.height), Offset(x + size.height, 0f), 3.dp.toPx())
                            x += abstand
                        }
                    }
                }
                z.termine.filter { !it.ganztags && KalenderRaster.amTag(it, d) }.forEach { t: Termin ->
                    val a = KalenderLogik.anteilAm(d, t.beginn)
                    val b = KalenderLogik.anteilAm(d, t.ende).coerceAtLeast(a + 0.015f).coerceAtMost(1f)
                    Box(Modifier.offset(x = breite * a, y = 3.dp).width(breite * (b - a)).height(16.dp).clip(RoundedCornerShape(4.dp)).background(t.grund()))
                }
                Box(Modifier.offset(x = breite / 3).width(1.dp).fillMaxHeight().background(Farben.Blatt))
                Box(Modifier.offset(x = breite * 2 / 3).width(1.dp).fillMaxHeight().background(Farben.Blatt))
            }
            Text(info, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal), color = Farben.TextLeise, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    HorizontalDivider(color = Farben.Nebel)
}

