package at.lukas.sbhome.ui

import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.HeuteKarte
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
                Box(Modifier.clickable { oeffne(k) }) {
                    ModulVorschau(farbe = k.farbe, titel = k.titel, text = k.text)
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
