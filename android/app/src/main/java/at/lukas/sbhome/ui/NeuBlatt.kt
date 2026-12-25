package at.lukas.sbhome.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.NeuArt
import at.lukas.sbhome.core.ui.NeuLogik
import at.lukas.sbhome.core.ui.NeuOrt
import at.lukas.sbhome.core.ui.NeuText
import at.lukas.sbhome.core.ui.SbModul
import at.lukas.sbhome.core.ui.Wahl
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val ZEIT = DateTimeFormatter.ofPattern("HH:mm")

/**
 * „Neu“ auf Heute und an der Pinnwand: gleich der Text, der Rest ist vorgeschlagen und hier änderbar. Das Blatt
 * bleibt für den nächsten Eintrag offen. [tag] ist der Tag, der ohne Angabe gilt.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NeuBlatt(
    arten: List<Pair<SbModul, NeuArt>>,
    tag: LocalDate?,
    /** Ruft zurück, sobald der Eintrag angelegt ist. */
    speichern: (SbModul, NeuArt, NeuText, NeuOrt?, angelegt: () -> Unit) -> Unit,
    schliessen: () -> Unit,
    heute: LocalDate = LocalDate.now(),
) {
    var text by rememberSaveable { mutableStateOf("") }
    var gewaehlt by rememberSaveable { mutableStateOf<String?>(null) }
    var ort by rememberSaveable { mutableStateOf<String?>(null) }
    // null = wie verstanden, "" = ohne Tag
    var eigenerTag by rememberSaveable { mutableStateOf<String?>(null) }
    var zuletzt by rememberSaveable { mutableStateOf<String?>(null) }
    val fokus = remember { FocusRequester() }
    LaunchedEffect(Unit) { fokus.requestFocus() }

    val gelesen = NeuLogik.lesen(text, heute)
    val moeglich = arten.filter { (_, a) -> !a.nurLink || gelesen.url != null }
    val (modul, art) = moeglich.firstOrNull { it.first.id == gewaehlt } ?: moeglich.maxByOrNull { it.second.passt(gelesen) } ?: return
    val fertig = gelesen.copy(tag = when (val e = eigenerTag) { null -> gelesen.tag ?: tag.takeIf { art.mitTag }; "" -> null; else -> LocalDate.parse(e) })
    val wohin = art.orte.firstOrNull { it.id == ort } ?: art.orte.firstOrNull()
    val los = {
        if (text.isBlank()) schliessen()
        else {
            speichern(modul, art, fertig, wohin) {
                zuletzt = if (art.mitTag) fertig.titelMitZeit else fertig.roh
                text = ""
                gewaehlt = null
                eigenerTag = null
            }
        }
    }
    ModalBottomSheet(onDismissRequest = schliessen, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Farben.Blatt) {
        Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = text, onValueChange = { text = it }, label = { Text("Neu") }, maxLines = 4,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { los() }),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).focusRequester(fokus),
            )
            Reihe { moeglich.forEach { (m, a) -> Wahl(a.name, m.id == modul.id, m.flaeche) { gewaehlt = m.id } } }
            if (art.mitTag) {
                Reihe {
                    val tage = (listOf(heute, heute.plusDays(1)) + listOfNotNull(gelesen.tag)).distinct().sorted()
                    tage.forEach { t -> Wahl(NeuLogik.tagText(t, heute), fertig.tag == t, modul.flaeche) { eigenerTag = t.toString() } }
                    Wahl("Ohne Tag", fertig.tag == null, modul.flaeche) { eigenerTag = "" }
                }
            } else if (art.mitZeit && (gelesen.tag != null || gelesen.zeit != null)) {
                val wann = listOfNotNull(NeuLogik.tagText(gelesen.tag ?: heute, heute), gelesen.zeit?.let(ZEIT::format)).joinToString(", ")
                Leise("$wann: ${gelesen.titel}")
            }
            if (art.orte.size > 1) Reihe { art.orte.forEach { o -> Wahl(if (o.geteilt) "${o.name}, geteilt" else o.name, o.id == wohin?.id, modul.flaeche) { ort = o.id } } }
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    zuletzt?.takeIf { text.isBlank() }?.let { "„$it“ ist gespeichert." }.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise, maxLines = 1, modifier = Modifier.weight(1f).padding(end = 12.dp),
                )
                Button(onClick = los, colors = ButtonDefaults.buttonColors(containerColor = Farben.Tinte, contentColor = Farben.Blatt)) {
                    Text(if (text.isBlank()) "Fertig" else art.knopf)
                }
            }
        }
    }
}

@Composable
private fun Leise(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))

@Composable
private fun Reihe(inhalt: @Composable () -> Unit) =
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { inhalt() }
