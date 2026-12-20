package at.lukas.sbhome.ui

import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.HeuteKarte
import at.lukas.sbhome.core.ui.KartenZeile
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import at.lukas.sbhome.kalender.KalenderLogik
import at.lukas.sbhome.kalender.ui.KalenderHeuteLinie
import at.lukas.sbhome.kalender.ui.KalenderHeuteTermine
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale


private val datumFormat = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)

/**
 * Startseite „Heute“: dunkler Kopf mit Gruß und der Tageslinie des Kalenders, darunter die Termine
 * („Als Nächstes“) und die Karten der Module. Den Kalender-Teil liefert das Kalender-Modul.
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
    /** Oben auf der weißen Fläche, z. B. „Heimserver nicht erreichbar“ (Entwurf D2). */
    hinweis: @Composable () -> Unit = {},
) {
    var jetzt by remember { mutableStateOf(ZonedDateTime.now()) }
    LifecycleResumeEffect(Unit) {
        jetzt = ZonedDateTime.now()
        onPauseOrDispose { }
    }

    Column(modifier.fillMaxSize().background(Farben.Weiss).verticalScroll(rememberScrollState())) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(Farben.Tinte)
                .statusBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    datumFormat.format(jetzt).replaceFirstChar { it.uppercase() },
                    color = Farben.TinteGedaempft,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(KalenderLogik.gruss(jetzt.toLocalTime()), color = Farben.Weiss, style = MaterialTheme.typography.headlineLarge)
            }
            if (kalenderAn) KalenderHeuteLinie()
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
            hinweis()
            if (kalenderAn) KalenderHeuteTermine(oeffne = kalenderOeffnen)

            // Karten der Module, z. B. fällige Wiedervorlagen der Leseliste
            karten.forEach { k ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.clickable { oeffne(k) }) {
                        ModulVorschau(farbe = k.farbe, titel = k.titel, text = k.text)
                    }
                    if (k.zeilen.isNotEmpty()) key(k.modul, k.titel) {
                        KartenZeilen(k) { z -> oeffne(k.copy(ziel = z.ziel ?: k.ziel)) }
                    }
                }
                HorizontalDivider(color = Farben.Linie)
            }
        }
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

private val zeilenHoehe = 52.dp

/**
 * Die Zeilen einer Karte mit Häkchen. Abgehakte bleiben kurz durchgestrichen stehen, mit „Rückgängig“.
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
    Column(liste.padding(start = 26.dp)) {
        zeilen.forEachIndexed { i, z ->
            val eben = kuerzlich.firstOrNull { it.zeile.id == z.id }
            val erledigt = z.erledigt || eben != null
            Row(
                Modifier.fillMaxWidth().heightIn(min = zeilenHoehe),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val abhaken = z.abhaken
                Box(
                    Modifier
                        .size(40.dp)
                        .then(
                            if (abhaken != null && eben == null) Modifier.clickable(
                                onClickLabel = if (erledigt) "Nicht erledigt" else "Erledigt",
                                role = Role.Checkbox,
                            ) {
                                abhaken(!erledigt)
                                if (!erledigt) {
                                    val neu = Kuerzlich(i, z.copy(erledigt = true))
                                    kuerzlich += neu
                                    scope.launch { delay(HeuteZeilenLogik.STEHEN_MS); kuerzlich -= neu }
                                }
                            } else Modifier,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .border(2.dp, karte.farbe, CircleShape)
                            .background(if (erledigt) karte.farbe else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (erledigt) Text("✓", color = Farben.Weiss, style = MaterialTheme.typography.labelMedium)
                    }
                }
                Column(
                    Modifier.weight(1f).clickable { oeffne(z) }.padding(vertical = 6.dp).padding(start = 6.dp),
                ) {
                    Text(
                        z.text,
                        style = MaterialTheme.typography.bodyLarge,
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
