package at.lukas.sbhome.ui

import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Atkinson
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import at.lukas.sbhome.kalender.KalenderLogik
import at.lukas.sbhome.kalender.Termin
import java.time.format.DateTimeFormatter
import java.util.Locale

private val datumFormat = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)

/** Startseite „Heute“: dunkler Kopf mit Tageslinie, darunter „Als Nächstes“. */
@Composable
fun HeuteSeite(
    modifier: Modifier = Modifier,
    leseFaellig: Int = 0,
    oeffneLeseliste: () -> Unit = {},
    vm: HeuteViewModel = viewModel(),
) {
    val z by vm.zustand.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        vm.neuLaden()
        onPauseOrDispose { }
    }
    val erlaubnis = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.neuLaden() }

    val heute = z.jetzt.toLocalDate()
    val heutigeTermine = z.termine.filter { !it.ganztags && it.beginn.toLocalDate() == heute }

    Column(modifier.fillMaxSize().background(Farben.Weiss).verticalScroll(rememberScrollState())) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(Farben.Tinte)
                .statusBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 44.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    datumFormat.format(z.jetzt).replaceFirstChar { it.uppercase() },
                    color = Farben.TinteGedaempft,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(KalenderLogik.gruss(z.jetzt.toLocalTime()), color = Farben.Weiss, style = MaterialTheme.typography.headlineLarge)
            }
            Tageslinie(z.jetzt, heutigeTermine)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(if (z.kalenderErlaubt) Farben.Verbunden else Farben.Warnung))
                Text(
                    if (z.kalenderErlaubt) "Kalender vom Handy, Stand ${"%02d:%02d".format(z.jetzt.hour, z.jetzt.minute)}" else "Kalender noch nicht freigegeben",
                    color = Farben.TinteGedaempft,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        Column(
            Modifier
                .offset(y = (-24).dp)
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(Farben.Weiss)
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Als Nächstes", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 6.dp))
                when {
                    !z.kalenderErlaubt -> Hinweis(
                        text = "Erlaube den Zugriff auf deinen Kalender, dann erscheinen hier deine Termine aus dem Google Kalender.",
                        knopf = "Kalender freigeben",
                        onKnopf = { erlaubnis.launch(Manifest.permission.READ_CALENDAR) },
                    )
                    z.laedt -> Text("Termine werden geladen …", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise)
                    else -> {
                        val liste = KalenderLogik.alsNaechstes(z.termine, z.jetzt)
                        if (liste.isEmpty()) {
                            Text("Heute und morgen stehen keine Termine an.", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise)
                        }
                        liste.forEach { TerminZeile(it, KalenderLogik.zeitText(it, heute)) }
                    }
                }
            }

            HorizontalDivider(color = Farben.Linie)

            if (leseFaellig > 0) {
                Box(Modifier.clickable(onClick = oeffneLeseliste)) {
                    ModulVorschau(
                        farbe = Farben.Leseliste,
                        titel = "Leseliste",
                        text = if (leseFaellig == 1) "1 Eintrag wartet in der Wiedervorlage auf dich." else "$leseFaellig Einträge warten in der Wiedervorlage auf dich.",
                    )
                }
                HorizontalDivider(color = Farben.Linie)
            }

            ModulVorschau(
                farbe = Farben.Todo,
                titel = "To-do",
                text = "Microsoft To Do wird im nächsten Schritt verbunden. Dann stehen deine fälligen Aufgaben hier zum Abhaken.",
            )
        }
    }
}

/** Horizontale Linie von 6 bis 24 Uhr mit Terminen und der aktuellen Zeit. */
@Composable
private fun Tageslinie(jetzt: java.time.ZonedDateTime, termine: List<Termin>) {
    val tag = jetzt.toLocalDate()
    val jetztAnteil = KalenderLogik.anteil(jetzt.toLocalTime())
    val beschreibung = if (termine.isEmpty()) "Tageslinie, heute keine Termine" else
        "Tageslinie mit ${termine.size} Terminen heute"
    Column(Modifier.semantics { contentDescription = beschreibung }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(40.dp)) {
            val breite = maxWidth
            Box(Modifier.fillMaxWidth().height(2.dp).offset(y = 19.dp).background(Farben.TinteHell))
            Box(Modifier.width(breite * jetztAnteil).height(2.dp).offset(y = 19.dp).background(Color(0xFF8D9BB8)))
            termine.forEach { t ->
                val a = KalenderLogik.anteilAm(tag, t.beginn)
                val b = KalenderLogik.anteilAm(tag, t.ende).coerceAtLeast(a + 0.02f).coerceAtMost(1f)
                val vorbei = t.ende.isBefore(jetzt)
                Box(
                    Modifier
                        .offset(x = breite * a, y = 12.dp)
                        .width(breite * (b - a))
                        .height(16.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (vorbei) Color(0xFF5B6B8C) else Farben.KalenderHell),
                )
            }
            Box(Modifier.offset(x = breite * jetztAnteil - 1.dp).width(2.dp).fillMaxHeight().background(Farben.Weiss))
            Box(Modifier.offset(x = breite * jetztAnteil - 5.dp, y = (-2).dp).size(10.dp).clip(CircleShape).background(Farben.Weiss))
        }
        BoxWithConstraints(Modifier.fillMaxWidth().height(16.dp)) {
            val breite = maxWidth
            val klein = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal)
            Text("6", color = Farben.TinteGedaempft, style = klein)
            if (jetztAnteil !in 0.25f..0.42f) {
                Text("12", color = Farben.TinteGedaempft, style = klein, modifier = Modifier.offset(x = breite / 3 - 6.dp))
            }
            Text(
                "%02d:%02d".format(jetzt.hour, jetzt.minute),
                color = Farben.Weiss,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.offset(x = (breite * jetztAnteil - 16.dp).coerceIn(16.dp, breite - 56.dp)),
            )
            Text("24", color = Farben.TinteGedaempft, style = klein, modifier = Modifier.align(Alignment.CenterEnd))
        }
    }
}

@Composable
private fun TerminZeile(t: Termin, zeit: String) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            zeit,
            color = Farben.Kalender,
            fontWeight = FontWeight(800),
            fontSize = if (zeit.length > 5) 14.sp else 17.sp,
            fontFamily = Atkinson,
            modifier = Modifier.width(64.dp),
        )
        Box(Modifier.width(3.dp).height(36.dp).clip(RoundedCornerShape(2.dp)).background(Farben.KalenderHell))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(t.titel, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("Kalender, ${t.kalender}", style = MaterialTheme.typography.bodySmall, color = Farben.TextLeise, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Hinweis(text: String, knopf: String, onKnopf: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise)
        Button(
            onClick = onKnopf,
            colors = ButtonDefaults.buttonColors(containerColor = Farben.Tinte),
            modifier = Modifier.heightIn(min = 44.dp),
        ) { Text(knopf, fontFamily = Atkinson, fontWeight = FontWeight(600)) }
    }
}

@Composable
private fun ModulVorschau(farbe: Color, titel: String, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 5.dp).size(12.dp).clip(CircleShape).background(farbe))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(titel, style = MaterialTheme.typography.titleMedium)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise)
        }
    }
}
