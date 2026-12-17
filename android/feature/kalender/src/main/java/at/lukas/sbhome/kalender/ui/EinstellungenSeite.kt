package at.lukas.sbhome.kalender.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Kopf
import at.lukas.sbhome.kalender.Ansicht
import at.lukas.sbhome.kalender.KalenderViewModel
import at.lukas.sbhome.kalender.TerminEingabe
import java.time.DayOfWeek

/** Was dauerhaft gilt: Startansicht, Kalender für neue Termine, Wochenbeginn. Das Einblenden steht im Menü. */
@Composable
internal fun EinstellungenSeite(modifier: Modifier, vm: KalenderViewModel, zurueck: () -> Unit) {
    val e by vm.einstellungen.collectAsStateWithLifecycle()
    val kalender by vm.kalender.collectAsStateWithLifecycle()
    Column(modifier.fillMaxSize().background(Farben.Weiss)) {
        Kopf("Einstellungen", unter = "Kalender", zurueck = zurueck, einstellungen = null)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Gruppe("Startansicht", "So öffnet sich das Modul.") {
                Ansicht.entries.forEach { a ->
                    FilterChip(selected = e.start == a, onClick = { vm.einstellen { it.copy(start = a) } }, label = { Text(a.text) })
                }
            }
            val schreibbar = kalender.filter { it.schreibbar }
            val aktuell = e.standard?.takeIf { id -> schreibbar.any { it.id == id } } ?: TerminEingabe.vorschlag(kalender)
            Gruppe("Kalender für neue Termine", "Vorauswahl im Formular „Neuer Termin“.") {
                schreibbar.forEach { k ->
                    FilterChip(
                        selected = aktuell == k.id,
                        onClick = { vm.einstellen { it.copy(standard = k.id) } },
                        label = { Text(k.name) },
                        leadingIcon = { Box(Modifier.size(12.dp).clip(RoundedCornerShape(4.dp)).background(Color(k.farbe))) },
                    )
                }
            }
            Gruppe("Woche beginnt am", "Gilt für Woche, 2 Wochen und Monat.") {
                listOf(DayOfWeek.MONDAY to "Montag", DayOfWeek.SUNDAY to "Sonntag").forEach { (tag, text) ->
                    FilterChip(selected = e.wochenbeginn == tag, onClick = { vm.einstellen { it.copy(wochenbeginn = tag) } }, label = { Text(text) })
                }
            }
            Text(
                "Welche Kalender zu sehen sind, schaltest du im Menü (drei Punkte) unter „Kalender einblenden …“ um.",
                style = MaterialTheme.typography.bodySmall,
                color = Farben.TextLeise,
            )
        }
    }
}

@Composable
private fun Gruppe(titel: String, info: String, inhalt: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(titel, style = MaterialTheme.typography.titleMedium, color = Farben.Tinte)
        Text(info, style = MaterialTheme.typography.bodySmall, color = Farben.TextLeise)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { inhalt() }
    }
}
