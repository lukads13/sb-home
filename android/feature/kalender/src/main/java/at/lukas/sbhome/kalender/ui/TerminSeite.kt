package at.lukas.sbhome.kalender.ui

import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Kopf
import at.lukas.sbhome.core.ui.MenueEintrag
import at.lukas.sbhome.kalender.KalenderRaster
import at.lukas.sbhome.kalender.KalenderViewModel
import at.lukas.sbhome.kalender.TerminDetails

/** Detailseite eines Termins: Zeit, Ort, Erinnerung, Kalender und Beschreibung. */
@Composable
internal fun TerminSeite(
    modifier: Modifier,
    vm: KalenderViewModel,
    zurueck: () -> Unit,
    menue: @Composable (TerminDetails) -> List<MenueEintrag> = { emptyList() },
) {
    val d by vm.details.collectAsStateWithLifecycle()
    val context = LocalContext.current
    Column(modifier.fillMaxSize().background(Farben.Weiss)) {
        val det = d
        Kopf(
            "Termin",
            zurueck = zurueck,
            menue = det?.let { menue(it) + MenueEintrag("In Google Kalender öffnen") { inGoogleKalender(context, it) } }.orEmpty(),
        )
        if (det == null) {
            Text("Termin wird geladen …", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise, modifier = Modifier.padding(20.dp))
            return@Column
        }
        val t = det.termin
        val grund = t.grund()
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(
                Modifier.fillMaxWidth().background(grund).padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(t.kalender, style = MaterialTheme.typography.labelLarge, color = schriftAuf(grund))
                Text(t.titel, style = MaterialTheme.typography.headlineLarge, color = schriftAuf(grund))
                Text(
                    "${KalenderRaster.datumLang(t.beginn.toLocalDate())} · ${KalenderRaster.zeitspanne(t)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = schriftAuf(grund),
                )
            }
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                if (t.ort.isNotBlank()) {
                    Zeile("Ort") {
                        Text(t.ort, style = MaterialTheme.typography.titleMedium, color = Farben.Tinte)
                        OutlinedButton(onClick = { inMaps(context, t.ort) }, modifier = Modifier.padding(top = 6.dp)) { Text("In Maps öffnen") }
                    }
                }
                if (det.wiederkehrend) Zeile("Wiederholung") { Text("Wiederholt sich", style = MaterialTheme.typography.bodyLarge, color = Farben.Tinte) }
                Zeile("Erinnerung") {
                    Text(
                        if (det.erinnerungen.isEmpty()) "Keine" else det.erinnerungen.joinToString(", ") { KalenderRaster.erinnerungText(it) },
                        style = MaterialTheme.typography.bodyLarge,
                        color = Farben.Tinte,
                    )
                }
                Zeile("Kalender") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(14.dp).clip(RoundedCornerShape(4.dp)).background(grund))
                        Text(t.kalender, style = MaterialTheme.typography.bodyLarge, color = Farben.Tinte, modifier = Modifier.padding(start = 10.dp))
                    }
                }
                if (det.beschreibung.isNotBlank()) {
                    Zeile("Beschreibung") { Text(det.beschreibung, style = MaterialTheme.typography.bodyLarge, color = Farben.Tinte) }
                }
                Text(
                    "Erinnern tut die Google-Kalender-App.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Farben.TextLeise,
                    modifier = Modifier.padding(top = 14.dp),
                )
            }
        }
    }
}

@Composable
private fun Zeile(titel: String, inhalt: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Text(titel, style = MaterialTheme.typography.bodySmall, color = Farben.TextLeise, modifier = Modifier.width(104.dp).padding(top = 3.dp))
        Column(Modifier.weight(1f)) { inhalt() }
    }
    HorizontalDivider(color = Farben.Linie)
}

private fun inMaps(context: android.content.Context, ort: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(ort)))
    try { context.startActivity(intent) } catch (e: ActivityNotFoundException) {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(ort))))
    }
}

private fun inGoogleKalender(context: android.content.Context, d: TerminDetails) {
    val intent = Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, d.termin.id))
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, d.termin.beginn.toInstant().toEpochMilli())
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, d.termin.ende.toInstant().toEpochMilli())
    runCatching { context.startActivity(intent) }
}
