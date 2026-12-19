package at.lukas.sbhome.todo.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.todo.Aufgabe
import at.lukas.sbhome.todo.ErinnerLogik
import at.lukas.sbhome.todo.Liste
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/** Zeile „Erinnern“ in der Detailseite mit dem Auswahlblatt. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Erinnern(a: Aufgabe, l: Liste, partner: String, setzen: (Instant?) -> Unit, zeile: @Composable (String, String, Boolean, () -> Unit) -> Unit) {
    val context = LocalContext.current
    val erlaubnis = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    var blatt by rememberSaveable { mutableStateOf(false) }
    var datumWahl by rememberSaveable { mutableStateOf(false) }
    var gewaehltesDatum by rememberSaveable { mutableStateOf<String?>(null) }
    val zone = ZoneId.systemDefault()
    val jetzt = LocalDateTime.now()
    val heute = jetzt.toLocalDate()

    val waehlen: (LocalDateTime) -> Unit = { t ->
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) erlaubnis.launch(Manifest.permission.POST_NOTIFICATIONS)
        setzen(ErinnerLogik.zuInstant(t, zone))
    }

    val wert = a.erinnerung?.let { e ->
        val t = LocalDateTime.ofInstant(e, zone)
        ErinnerLogik.text(t, heute) + if (t.isBefore(jetzt)) " (vorbei)" else ""
    } ?: "Keine Erinnerung"
    zeile(wert, hinweis(a, l, partner), a.erinnerung != null) { blatt = true }

    if (blatt) {
        ModalBottomSheet(onDismissRequest = { blatt = false }, containerColor = Farben.Weiss) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 12.dp)) {
                Text("Erinnern", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
                ErinnerLogik.optionen(jetzt, a.faellig).forEach { o ->
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable(enabled = o.geht) {
                                blatt = false
                                if (o.zeit == null) datumWahl = true else waehlen(o.zeit)
                            }
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(o.text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold,
                            color = if (o.geht) Farben.Tinte else Farben.TextLeise, modifier = Modifier.weight(1f))
                        Text(o.hinweis, style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise)
                    }
                }
                if (a.erinnerung != null) {
                    TextButton(onClick = { blatt = false; setzen(null) }, modifier = Modifier.padding(horizontal = 8.dp)) {
                        Text("Erinnerung entfernen", color = Farben.Kalender)
                    }
                }
            }
        }
    }

    if (datumWahl) {
        val start = (a.faellig ?: heute).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val zustand = rememberDatePickerState(initialSelectedDateMillis = start)
        DatePickerDialog(
            onDismissRequest = { datumWahl = false },
            confirmButton = {
                TextButton(onClick = {
                    datumWahl = false
                    gewaehltesDatum = zustand.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString() }
                }) { Text("Weiter") }
            },
            dismissButton = { TextButton(onClick = { datumWahl = false }) { Text("Abbrechen") } },
        ) { DatePicker(state = zustand) }
    }

    gewaehltesDatum?.let { d ->
        val uhr = rememberTimePickerState(initialHour = ErinnerLogik.MORGENS.hour, initialMinute = 0, is24Hour = true)
        AlertDialog(
            onDismissRequest = { gewaehltesDatum = null },
            title = { Text("Uhrzeit") },
            text = { TimePicker(state = uhr) },
            confirmButton = {
                TextButton(onClick = {
                    gewaehltesDatum = null
                    waehlen(LocalDate.parse(d).atTime(LocalTime.of(uhr.hour, uhr.minute)))
                }) { Text("Übernehmen") }
            },
            dismissButton = { TextButton(onClick = { gewaehltesDatum = null }) { Text("Abbrechen") } },
        )
    }
}

/** Wer die Erinnerung bekommt, als kurzer Satz unter der Zeile (nur in geteilten Listen). */
private fun hinweis(a: Aufgabe, l: Liste, partner: String): String = when {
    !l.geteilt -> ""
    a.zustaendig != null -> "Kommt nur bei ${a.zustaendig}, weil zuständig."
    else -> "Kommt bei dir und $partner."
}
