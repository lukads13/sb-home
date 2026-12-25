package at.lukas.sbhome.ui

import at.lukas.sbhome.core.ui.NeuKnopfPlatz
import androidx.compose.foundation.layout.offset
import at.lukas.sbhome.kalender.ui.KalenderHeuteTag
import at.lukas.sbhome.kalender.ui.KalenderHeuteStand
import at.lukas.sbhome.kalender.ui.KalenderHeuteMorgen
import at.lukas.sbhome.core.ui.AbhakKreis
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.selection.toggleable
import at.lukas.sbhome.core.ui.Kopf
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.HeuteKarte
import at.lukas.sbhome.core.ui.KartenZeile
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.TextButton
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale


private val wochentag = DateTimeFormatter.ofPattern("EEEE", Locale.GERMAN)
private val datum = DateTimeFormatter.ofPattern("d. MMMM", Locale.GERMAN)

/**
 * Startseite „Heute“: ein Blatt für den Tag. Im Kopf der Wochentag und der Stand des Tages, darunter die Termine
 * mit der Uhrzeit dazwischen, dann was die Module für heute haben, zuletzt morgen. Die Teile des Kalenders
 * liefert das Kalender-Modul.
 */
@Composable
fun HeuteSeite(
    modifier: Modifier = Modifier,
    karten: List<HeuteKarte> = emptyList(),
    oeffne: (HeuteKarte) -> Unit = {},
    /** false, wenn das Kalender-Modul für dieses Profil ausgeblendet ist. */
    kalenderAn: Boolean = true,
    /** Öffnet das Kalender-Modul an einer Stelle, z. B. „tag/2026-12-17“. */
    kalenderOeffnen: (String) -> Unit = {},
    /** Oben auf dem Blatt, z. B. „Heimserver nicht erreichbar“. */
    hinweis: @Composable () -> Unit = {},
) {
    var jetzt by remember { mutableStateOf(ZonedDateTime.now()) }
    LifecycleResumeEffect(Unit) {
        jetzt = ZonedDateTime.now()
        onPauseOrDispose { }
    }

    Column(modifier.fillMaxSize().background(Farben.Weiss).verticalScroll(rememberScrollState())) {
        Kopf(wochentag.format(jetzt), unter = datum.format(jetzt), stand = if (kalenderAn) ({ KalenderHeuteStand(kalenderOeffnen) }) else null)
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 4.dp, bottom = NeuKnopfPlatz), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            hinweis()
            if (kalenderAn) KalenderHeuteTag(kalenderOeffnen)
            karten.forEach { k ->
                key(k.modul, k.ziel) {
                    Column {
                        KartenKopf(k) { oeffne(k) }
                        if (k.zeilen.isNotEmpty()) KartenZeilen(k) { z -> oeffne(k.copy(ziel = z.ziel ?: k.ziel)) }
                    }
                }
            }
            if (kalenderAn) KalenderHeuteMorgen(kalenderOeffnen)
        }
    }
}

/** Überschrift einer Karte, führt ins Modul: Titel, daneben klein der Stand, darunter ein Hinweis. */
@Composable
private fun KartenKopf(k: HeuteKarte, oeffnen: () -> Unit) {
    Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClickLabel = "Öffnen", onClick = oeffnen), verticalArrangement = Arrangement.Center) {
        Row {
            Text(k.titel, style = MaterialTheme.typography.titleLarge, modifier = Modifier.alignByBaseline().semantics { heading() })
            if (k.stand.isNotEmpty()) {
                Text(k.stand, style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise, modifier = Modifier.padding(start = 9.dp).alignByBaseline())
            }
        }
        if (k.text.isNotEmpty()) Text(k.text, style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise)
    }
}

private val zeilenHoehe = 52.dp

/**
 * Die Zeilen einer Karte zum Abhaken. Abgehakte bleiben kurz durchgestrichen stehen, mit „Rückgängig“.
 * Ab [HeuteZeilenLogik.SICHTBAR] Zeilen ist die Liste in sich scrollbar.
 */
@Composable
private fun KartenZeilen(karte: HeuteKarte, oeffne: (KartenZeile) -> Unit) {
    val kuerzlich = remember { mutableStateListOf<Kuerzlich<KartenZeile>>() }
    val scope = rememberCoroutineScope()
    val zeilen = HeuteZeilenLogik.mitKuerzlich(karte.zeilen, kuerzlich) { it.id }
    val liste = if (zeilen.size > HeuteZeilenLogik.SICHTBAR) {
        Modifier.heightIn(max = zeilenHoehe * HeuteZeilenLogik.SICHTBAR).verticalScroll(rememberScrollState())
    } else Modifier
    Column(liste) {
        zeilen.forEachIndexed { i, z ->
            val eben = kuerzlich.firstOrNull { it.zeile.id == z.id }
            val erledigt = z.erledigt || eben != null
            Row(
                Modifier.fillMaxWidth().heightIn(min = zeilenHoehe),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val abhaken = z.abhaken
                AbhakKreis(
                    z.id,
                    erledigt,
                    // Der Kreis sitzt am Rand des Texts, der Finger trifft trotzdem 48 dp.
                    Modifier.offset(x = (-9).dp).clip(CircleShape).then(
                        if (abhaken != null && eben == null) Modifier.toggleable(erledigt, role = Role.Checkbox) {
                            abhaken(!erledigt)
                            if (!erledigt) {
                                val neu = Kuerzlich(i, z.copy(erledigt = true))
                                kuerzlich += neu
                                scope.launch { delay(HeuteZeilenLogik.STEHEN_MS); kuerzlich -= neu }
                            }
                        } else Modifier,
                    ).semantics { contentDescription = "${z.text} erledigt" },
                )
                Column(
                    Modifier.weight(1f).clickable { oeffne(z) }.padding(vertical = 6.dp).padding(start = 8.dp),
                ) {
                    Text(
                        z.text,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (erledigt) Farben.TextLeise else Farben.Tinte,
                        textDecoration = if (erledigt) TextDecoration.LineThrough else null,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    z.unter?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Farben.TextLeise, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
                if (eben != null) {
                    TextButton(onClick = { z.abhaken?.invoke(false); kuerzlich -= eben }) { Text("Rückgängig") }
                }
            }
        }
    }
}
