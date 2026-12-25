package at.lukas.sbhome.ui

import at.lukas.sbhome.core.ui.NeuKnopfPlatz
import at.lukas.sbhome.core.daten.Sammlung
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.lukas.sbhome.core.ui.AbhakKreis
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Kopf
import at.lukas.sbhome.core.ui.PinnKarte
import at.lukas.sbhome.core.ui.PinnZeile
import at.lukas.sbhome.core.ui.PinnZettel
import at.lukas.sbhome.core.ui.SbModul
import at.lukas.sbhome.core.ui.Symbole
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Ein Zettel oder eine Karte mit dem Modul, dessen Farbe sie trägt. */
data class AnDerWand<T>(val modul: SbModul, val was: T)

object WandLogik {
    /** Kommende Tage, der nächste zuerst. Was vorbei ist, fällt von selbst weg. */
    fun <T> zaehler(alle: List<T>, tag: (T) -> LocalDate?, heute: LocalDate): List<T> =
        alle.filter { t -> tag(t)?.isBefore(heute) == false }.sortedBy { tag(it) }

    fun tageText(tage: Long): String = when (tage) {
        0L -> "Heute ist es so weit"
        1L -> "Tag bis"
        else -> "Tage bis"
    }
}

/**
 * Die Pinnwand: was länger gilt als einen Tag (docs/DESIGN.md). Oben die Tage bis zu einem Fest, darunter in zwei
 * Spalten, was die Module von selbst aufhängen und was angeheftet wurde.
 */
@Composable
fun PinnwandSeite(
    karten: List<AnDerWand<PinnKarte>>,
    zettel: List<AnDerWand<PinnZettel>>,
    oeffne: (modul: String, ziel: String) -> Unit,
    abnehmen: (modul: String, eintrag: String) -> Unit,
    /** Suchen, die an der Wand hängen, mit dem, was gerade dazu passt. */
    sammlungen: List<Pair<Sammlung, List<Fundgruppe>>> = emptyList(),
    sammlungOeffnen: (Sammlung) -> Unit = {},
    sammlungAbnehmen: (Sammlung) -> Unit = {},
    heute: LocalDate = LocalDate.now(),
) {
    val zaehler = WandLogik.zaehler(zettel, { it.was.tag }, heute)
    val uebrige = zettel.filter { it.was.tag == null }
    Column(Modifier.fillMaxSize().background(Farben.Blatt).verticalScroll(rememberScrollState())) {
        Kopf("Pinnwand", unter = "Was länger gilt als heute")
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(top = 10.dp, bottom = NeuKnopfPlatz), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            zaehler.forEach { z -> key(z.modul.id, z.was.eintrag) { Zaehler(z, ChronoUnit.DAYS.between(heute, z.was.tag), oeffne, abnehmen) } }
            val stuecke: List<@Composable () -> Unit> =
                karten.map { k -> @Composable { key(k.modul.id, k.was.titel) { Karte(k) { oeffne(k.modul.id, it) } } } } +
                    sammlungen.map { (s, g) -> @Composable { key(s.id) { SammelZettel(s, g, { sammlungOeffnen(s) }) { sammlungAbnehmen(s) } } } } +
                    uebrige.map { z -> @Composable { key(z.modul.id, z.was.eintrag) { Zettel(z, oeffne, abnehmen) } } }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (spalte in 0..1) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        stuecke.forEachIndexed { i, s -> if (i % 2 == spalte) Box(Modifier.rotate(NEIGUNG[i % NEIGUNG.size])) { s() } }
                    }
                }
            }
            if (zettel.size + sammlungen.size < 3) {
                Text(
                    "Häng auf, was du nicht vergessen willst: Im Menü jedes Eintrags gibt es „An die Pinnwand“. Ein Termin zählt hier die Tage.",
                    style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise, modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                )
            }
        }
    }
}

/** Leicht schief, wie aufgehängt. */
private val NEIGUNG = floatArrayOf(-0.8f, 0.7f, 0.6f, -0.6f)
private val ZettelForm = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 4.dp, bottomEnd = 18.dp)

@Composable
private fun Papier(farbe: Color, modifier: Modifier = Modifier, inhalt: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth()) {
        Box(modifier.fillMaxWidth().clip(ZettelForm).background(farbe)) { inhalt() }
        // Der Pin
        Box(Modifier.align(Alignment.TopCenter).offset(y = (-6).dp).size(16.dp).border(3.dp, Farben.AufDunkel, CircleShape).padding(2.dp).background(Farben.AufFarbe, CircleShape))
    }
}

@Composable
private fun Angeheftet(z: AnDerWand<PinnZettel>, oeffne: (String, String) -> Unit, abnehmen: (String, String) -> Unit, inhalt: @Composable () -> Unit) =
    Haengend(z.modul.flaeche, { oeffne(z.modul.id, z.was.ziel) }, { abnehmen(z.modul.id, z.was.eintrag) }, inhalt)

/** Antippen öffnet, langes Drücken nimmt ab; ohne [abnehmen] geht nur das Öffnen. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Haengend(farbe: Color, oeffnen: () -> Unit, abnehmen: (() -> Unit)?, inhalt: @Composable () -> Unit) {
    var menue by remember { mutableStateOf(false) }
    Papier(farbe) {
        Box(
            Modifier.fillMaxWidth().combinedClickable(
                onClickLabel = "Öffnen", onClick = oeffnen,
                onLongClickLabel = "Von der Pinnwand nehmen".takeIf { abnehmen != null }, onLongClick = abnehmen?.let { { menue = true } },
            ),
        ) { inhalt() }
        DropdownMenu(expanded = menue, onDismissRequest = { menue = false }, containerColor = Farben.Blatt) {
            DropdownMenuItem(text = { Text("Von der Pinnwand nehmen", color = Farben.Tinte) }, onClick = { menue = false; abnehmen?.invoke() })
        }
    }
}

@Composable
private fun Zaehler(z: AnDerWand<PinnZettel>, tage: Long, oeffne: (String, String) -> Unit, abnehmen: (String, String) -> Unit) = Angeheftet(z, oeffne, abnehmen) {
    Row(Modifier.heightIn(min = 76.dp).padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (tage == 0L) "!" else "$tage", style = MaterialTheme.typography.headlineLarge.copy(fontSize = 46.sp, lineHeight = 50.sp), color = Farben.AufFarbe, modifier = Modifier.widthIn(min = 40.dp))
        Column(Modifier.padding(start = 16.dp)) {
            Text(WandLogik.tageText(tage), style = MaterialTheme.typography.bodyMedium, color = Farben.AufFarbe)
            Text(z.was.titel, style = MaterialTheme.typography.titleLarge, color = Farben.AufFarbe, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Zettel(z: AnDerWand<PinnZettel>, oeffne: (String, String) -> Unit, abnehmen: (String, String) -> Unit) = Angeheftet(z, oeffne, abnehmen) {
    Column(Modifier.heightIn(min = 64.dp).padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(z.modul.symbol, contentDescription = z.modul.titel, tint = Farben.AufFarbe, modifier = Modifier.size(16.dp))
            if (z.was.geteilt) Text("geteilt", style = MaterialTheme.typography.bodySmall, color = Farben.AufFarbe, modifier = Modifier.padding(start = 6.dp))
        }
        Text(z.was.titel, style = MaterialTheme.typography.titleMedium, color = Farben.AufFarbe, maxLines = 3, overflow = TextOverflow.Ellipsis)
        if (z.was.text.isNotBlank()) Text(z.was.text, style = MaterialTheme.typography.bodyMedium, color = Farben.AufFarbe, maxLines = 5, overflow = TextOverflow.Ellipsis)
    }
}

/** Eine Sammlung: heller Zettel mit einem Punkt je Modul, das etwas beiträgt. */
@Composable
private fun SammelZettel(s: Sammlung, gruppen: List<Fundgruppe>, oeffnen: () -> Unit, abnehmen: () -> Unit) =
    Haengend(Farben.Nebel, oeffnen, abnehmen.takeIf { !s.fremd }) {
        Column(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                gruppen.forEach { Box(Modifier.size(12.dp).background(it.modul.flaeche, CircleShape)) }
                if (s.geteilt) Text("geteilt", style = MaterialTheme.typography.bodySmall, color = Farben.AufFarbe)
            }
            Text(s.name, style = MaterialTheme.typography.titleMedium, color = Farben.AufFarbe, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(sammlungStand(gruppen), style = MaterialTheme.typography.bodySmall, color = Farben.TextLeise)
            // Reihum aus jedem Modul das Beste
            gruppen.flatMap { g -> g.treffer.withIndex().map { (i, t) -> Triple(i, g.modul, t) } }.sortedBy { it.first }.take(3).forEach { (_, m, t) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(m.symbol, contentDescription = m.titel, tint = Farben.AufFarbe, modifier = Modifier.size(14.dp))
                    Text(t.titel, style = MaterialTheme.typography.bodyMedium, color = Farben.AufFarbe, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
    }

@Composable
private fun Karte(k: AnDerWand<PinnKarte>, oeffne: (String) -> Unit) {
    // Abgehaktes bleibt kurz stehen, damit man es zurücknehmen kann.
    val eben = remember { mutableStateListOf<Pair<Int, PinnZeile>>() }
    val scope = rememberCoroutineScope()
    val zeilen = k.was.zeilen.filter { z -> eben.none { it.second.id == z.id } }.toMutableList()
    eben.forEach { (i, z) -> zeilen.add(i.coerceAtMost(zeilen.size), z) }
    Papier(k.modul.flaeche) {
        Column(Modifier.padding(start = 12.dp, end = 10.dp, top = 16.dp, bottom = 10.dp)) {
            Text(k.was.titel, style = MaterialTheme.typography.titleMedium, color = Farben.AufFarbe, modifier = Modifier.semantics { heading() })
            if (zeilen.isEmpty()) Text("Nichts offen", style = MaterialTheme.typography.bodyMedium, color = Farben.AufFarbe, modifier = Modifier.padding(vertical = 4.dp))
            zeilen.forEachIndexed { i, z ->
                val erledigt = eben.any { it.second.id == z.id }
                val abhaken = z.abhaken
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (abhaken != null) {
                        AbhakKreis(
                            z.id, erledigt,
                            rand = Farben.AufFarbe,
                            modifier = Modifier.offset(x = (-10).dp).clip(CircleShape).toggleable(erledigt, role = Role.Checkbox) { an ->
                                abhaken(an)
                                if (an) {
                                    val neu = i to z
                                    eben += neu
                                    scope.launch { delay(HeuteZeilenLogik.STEHEN_MS); eben -= neu }
                                } else eben.removeAll { it.second.id == z.id }
                            }.semantics { contentDescription = "${z.text} erledigt" },
                        )
                    }
                    Column(
                        Modifier.weight(1f).heightIn(min = 48.dp).clickable(onClickLabel = "Öffnen") { oeffne(z.ziel) }.padding(vertical = 6.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            z.text, style = MaterialTheme.typography.bodyMedium, color = Farben.AufFarbe, maxLines = 3, overflow = TextOverflow.Ellipsis,
                            textDecoration = if (erledigt) TextDecoration.LineThrough else null,
                        )
                        z.anteil?.let { a ->
                            Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(5.dp).clip(CircleShape).background(Farben.AufFarbe.copy(alpha = 0.2f))) {
                                Box(Modifier.fillMaxWidth(a.coerceIn(0f, 1f)).height(5.dp).clip(CircleShape).background(Farben.AufFarbe))
                            }
                        }
                    }
                }
            }
            val mehrZiel = k.was.mehrZiel
            if (k.was.mehr > 0 && mehrZiel != null) {
                Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { oeffne(mehrZiel) }, contentAlignment = Alignment.CenterStart) {
                    Text("und ${k.was.mehr} weitere", style = MaterialTheme.typography.titleSmall, color = Farben.AufFarbe)
                }
            }
        }
    }
}
