package at.lukas.sbhome.kalender.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.lukas.sbhome.core.daten.ZeitEintrag
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.kalender.KalenderRaster
import at.lukas.sbhome.kalender.Termin
import java.time.LocalDate
import java.time.ZonedDateTime

private val STUNDE = 48.dp
private val RAND = 44.dp
private val HeuteGrund = Color(0xFFFFF6F0)
private val WochenendGrund = Color(0xFFF7F8FA)

private fun vorbei(t: Termin, jetzt: ZonedDateTime) = !t.ende.isAfter(jetzt)

/** Tag oder Woche: Stundenraster von 0 bis 24 Uhr, beim Öffnen auf 7 Uhr gescrollt. */
@Composable
internal fun Zeitraster(
    tage: List<LocalDate>,
    termine: List<Termin>,
    jetzt: ZonedDateTime,
    oeffne: (Termin) -> Unit,
    tagAntippen: (LocalDate) -> Unit,
    todos: List<ZeitEintrag> = emptyList(),
    todoAntippen: (ZeitEintrag) -> Unit = {},
) {
    val heute = jetzt.toLocalDate()
    val einTag = tage.size == 1
    Column(Modifier.fillMaxSize()) {
        if (!einTag) {
            Row(Modifier.fillMaxWidth().padding(start = RAND, end = 4.dp, top = 4.dp)) {
                tage.forEach { d ->
                    val istHeute = d == heute
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { tagAntippen(d) }
                            .semantics { contentDescription = "${KalenderRaster.datumLang(d)} als Tag zeigen" }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(KalenderRaster.wochentagKurz(d), style = MaterialTheme.typography.labelMedium, color = if (d < heute) Farben.TextLeise else Farben.Tinte)
                        Box(
                            Modifier.size(30.dp).clip(CircleShape).background(if (istHeute) Farben.Kalender else Color.Transparent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "${d.dayOfMonth}",
                                fontWeight = FontWeight(800),
                                fontSize = 16.sp,
                                color = when { istHeute -> Farben.Weiss; d < heute -> Farben.TextLeise; else -> Farben.Tinte },
                            )
                        }
                    }
                }
            }
        }
        val ganz = tage.map { d -> termine.filter { it.ganztags && KalenderRaster.amTag(it, d) } }
        val todosJeTag = tage.map { d -> todos.filter { it.tag == d } }
        if (ganz.any { it.isNotEmpty() } || todosJeTag.any { it.isNotEmpty() }) {
            Row(Modifier.fillMaxWidth().padding(start = RAND, end = 4.dp, top = 4.dp, bottom = 4.dp)) {
                tage.indices.forEach { i ->
                    Column(Modifier.weight(1f).padding(horizontal = 1.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        ganz[i].forEach { t -> Leiste(t, t.titel, oeffne) }
                        todosJeTag[i].forEach { e -> ToDoKaestchen(e, todoAntippen) }
                    }
                }
            }
        }
        HorizontalDivider(color = Farben.Linie)

        val scroll = rememberScrollState()
        val dichte = LocalDensity.current
        LaunchedEffect(tage.first()) { scroll.scrollTo(with(dichte) { (STUNDE * 7).roundToPx() }) }
        Row(Modifier.fillMaxSize().verticalScroll(scroll)) {
            Box(Modifier.width(RAND).height(STUNDE * 24)) {
                for (h in 1..23) {
                    Text(
                        if (einTag) "%02d:00".format(h) else "$h",
                        style = MaterialTheme.typography.labelMedium,
                        color = Farben.TextLeise,
                        modifier = Modifier.align(Alignment.TopEnd).offset(y = STUNDE * h - 8.dp).padding(end = 6.dp),
                    )
                }
            }
            Box(Modifier.weight(1f).height(STUNDE * 24).padding(end = 4.dp)) {
                Canvas(Modifier.fillMaxSize()) {
                    val schritt = size.height / 24
                    for (h in 1..23) drawLine(Farben.Linie.copy(alpha = 0.6f), Offset(0f, schritt * h), Offset(size.width, schritt * h), 1f)
                }
                Row(Modifier.fillMaxSize()) {
                    tage.forEach { d ->
                        val grund = when {
                            einTag -> Color.Transparent
                            d == heute -> HeuteGrund
                            d.dayOfWeek.value >= 6 -> WochenendGrund
                            else -> Color.Transparent
                        }
                        BoxWithConstraints(Modifier.weight(1f).fillMaxHeight().background(grund)) {
                            val breite = maxWidth
                            KalenderRaster.platzieren(termine, d).forEach { p ->
                                val spalte = breite / p.spalten
                                Block(
                                    p.termin,
                                    lang = einTag,
                                    vorbei = vorbei(p.termin, jetzt),
                                    oeffne = oeffne,
                                    modifier = Modifier
                                        .offset(x = spalte * p.spalte, y = STUNDE * 24 * p.von)
                                        .width(spalte)
                                        .height(STUNDE * 24 * (p.bis - p.von))
                                        .padding(1.dp),
                                )
                            }
                            if (d == heute) {
                                Box(
                                    Modifier
                                        .offset(y = STUNDE * 24 * KalenderRaster.anteilImTag(d, jetzt) - 1.dp)
                                        .fillMaxWidth()
                                        .height(2.dp)
                                        .background(Farben.Kalender),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Block(t: Termin, lang: Boolean, vorbei: Boolean, oeffne: (Termin) -> Unit, modifier: Modifier) {
    val grund = t.grund()
    Column(
        modifier
            .alpha(if (vorbei) 0.55f else 1f)
            .clip(RoundedCornerShape(if (lang) 8.dp else 5.dp))
            .background(grund)
            .clickable { oeffne(t) }
            .semantics { contentDescription = "${t.titel}, ${KalenderRaster.zeitspanne(t)}, Kalender ${t.kalender}" }
            .padding(horizontal = if (lang) 10.dp else 3.dp, vertical = if (lang) 4.dp else 2.dp),
    ) {
        Text(
            t.titel,
            color = schriftAuf(grund),
            fontWeight = FontWeight(if (lang) 700 else 600),
            fontSize = if (lang) 15.sp else 11.sp,
            lineHeight = if (lang) 18.sp else 13.sp,
            overflow = TextOverflow.Ellipsis,
        )
        if (lang) Text(KalenderRaster.zeitspanne(t) + " · " + t.kalender, color = schriftAuf(grund), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Schmale Leiste für ganztägige Termine und kleine Einträge. */
@Composable
private fun Leiste(t: Termin, text: String, oeffne: (Termin) -> Unit) {
    val grund = t.grund()
    Text(
        text,
        color = schriftAuf(grund),
        fontSize = 11.sp,
        lineHeight = 13.sp,
        fontWeight = FontWeight(600),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(grund)
            .clickable { oeffne(t) }
            .padding(horizontal = 3.dp, vertical = 2.dp),
    )
}

/** Zwei Wochen untereinander, je Tag eine Spalte mit den Terminen als Kärtchen. */
@Composable
internal fun ZweiWochen(
    tage: List<LocalDate>,
    termine: List<Termin>,
    jetzt: ZonedDateTime,
    oeffne: (Termin) -> Unit,
    tagAntippen: (LocalDate) -> Unit,
    todos: List<ZeitEintrag> = emptyList(),
    todoAntippen: (ZeitEintrag) -> Unit = {},
) {
    val heute = jetzt.toLocalDate()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 6.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        tage.chunked(7).forEach { woche ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "KW ${KalenderRaster.kw(woche.first())} · ${KalenderRaster.spanne(woche.first(), woche.last())}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Farben.TextLeise,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    woche.forEach { d ->
                        val istHeute = d == heute
                        Column(
                            Modifier
                                .weight(1f)
                                .heightIn(min = 180.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (istHeute) Color(0xFFFFE9DC) else Color(0xFFF3F5F8))
                                .clickable { tagAntippen(d) }
                                .padding(horizontal = 2.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(KalenderRaster.wochentagKurz(d), style = MaterialTheme.typography.labelMedium, color = if (istHeute) Farben.Kalender else Farben.Tinte)
                                Text("${d.dayOfMonth}", fontWeight = FontWeight(800), fontSize = 16.sp, color = if (istHeute) Farben.Kalender else Farben.Tinte)
                            }
                            KalenderRaster.termineAm(termine, d).forEach { t ->
                                val grund = t.grund()
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .alpha(if (vorbei(t, jetzt)) 0.55f else 1f)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(grund)
                                        .clickable { oeffne(t) }
                                        .padding(horizontal = 3.dp, vertical = 2.dp),
                                ) {
                                    if (!t.ganztags) Text(KalenderRaster.uhrzeit(t.beginn), color = schriftAuf(grund), fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight(700))
                                    Text(t.titel, color = schriftAuf(grund), fontSize = 11.sp, lineHeight = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            todos.filter { it.tag == d }.forEach { e -> ToDoKaestchen(e, todoAntippen) }
                        }
                    }
                }
            }
        }
    }
}

/** Monat als Raster mit farbigen Strichen je Termin, darunter die Termine des gewählten Tags. */
@Composable
internal fun Monat(
    tage: List<LocalDate>,
    datum: LocalDate,
    gewaehlt: LocalDate,
    termine: List<Termin>,
    jetzt: ZonedDateTime,
    oeffne: (Termin) -> Unit,
    tagAntippen: (LocalDate) -> Unit,
    todos: List<ZeitEintrag> = emptyList(),
    todoAntippen: (ZeitEintrag) -> Unit = {},
) {
    val heute = jetzt.toLocalDate()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 8.dp)) {
            tage.take(7).forEach { d ->
                Text(
                    KalenderRaster.wochentagKurz(d),
                    style = MaterialTheme.typography.labelMedium,
                    color = Farben.TextLeise,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
        Column(Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            tage.chunked(7).forEach { woche ->
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    woche.forEach { d ->
                        val imMonat = d.month == datum.month
                        val amTag = KalenderRaster.termineAm(termine, d)
                        val todosAmTag = todos.filter { it.tag == d }
                        Column(
                            Modifier
                                .weight(1f)
                                .height(62.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (d == gewaehlt) Farben.Auswahl else Color.Transparent)
                                .clickable { tagAntippen(d) }
                                .semantics {
                                    contentDescription = listOfNotNull(
                                        KalenderRaster.datumLang(d),
                                        "${amTag.size} Termine",
                                        KalenderRaster.todoText(todosAmTag.count { !it.erledigt }),
                                    ).joinToString(", ")
                                }
                                .padding(horizontal = 3.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Box(
                                Modifier.size(26.dp).clip(CircleShape).background(if (d == heute) Farben.Kalender else Color.Transparent),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "${d.dayOfMonth}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight(700),
                                    color = when { d == heute -> Farben.Weiss; imMonat -> Farben.Tinte; else -> Color(0xFF8D9BB8) },
                                )
                            }
                            // Höchstens drei Striche; gibt es To-dos, bekommen sie mindestens einen davon.
                            val termineGezeigt = amTag.take(if (todosAmTag.isEmpty()) 3 else 2)
                            termineGezeigt.forEach { t ->
                                Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(t.grund()))
                            }
                            // To-dos als hohler Strich, damit sie sich von Terminen abheben.
                            todosAmTag.take(3 - termineGezeigt.size).forEach { e ->
                                Box(Modifier.fillMaxWidth().height(5.dp).border(1.dp, Color(e.farbe), RoundedCornerShape(3.dp)))
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = Farben.Linie)
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(KalenderRaster.datumLang(gewaehlt), style = MaterialTheme.typography.titleLarge, color = Farben.Tinte)
            Spacer(Modifier.height(4.dp))
            val liste = KalenderRaster.termineAm(termine, gewaehlt)
            val todosGewaehlt = todos.filter { it.tag == gewaehlt }
            if (liste.isEmpty() && todosGewaehlt.isEmpty()) Text("Keine Termine.", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise, modifier = Modifier.padding(vertical = 8.dp))
            liste.forEach { t -> TerminZeile(t, jetzt, oeffne) }
            todosGewaehlt.forEach { e -> ToDoZeile(e, todoAntippen) }
        }
    }
}

/** Zeile in Listen: Zeit, Farbstrich, Titel und Kalender. */
@Composable
internal fun TerminZeile(t: Termin, jetzt: ZonedDateTime, oeffne: (Termin) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .alpha(if (vorbei(t, jetzt)) 0.6f else 1f)
            .clickable { oeffne(t) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            if (t.ganztags) "ganztags" else KalenderRaster.uhrzeit(t.beginn),
            style = MaterialTheme.typography.titleMedium,
            color = Farben.Tinte,
            modifier = Modifier.width(64.dp),
        )
        Box(Modifier.width(4.dp).height(36.dp).clip(RoundedCornerShape(2.dp)).background(t.grund()))
        Column(Modifier.weight(1f)) {
            Text(t.titel, style = MaterialTheme.typography.titleMedium, color = Farben.Tinte, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOf(KalenderRaster.zeitspanne(t), t.kalender).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = Farben.TextLeise,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
