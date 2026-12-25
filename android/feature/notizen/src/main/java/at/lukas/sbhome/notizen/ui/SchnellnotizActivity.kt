package at.lukas.sbhome.notizen.ui

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import at.lukas.sbhome.core.daten.AbgleichLogik
import at.lukas.sbhome.core.daten.ProfilSpeicher
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.SbHomeTheme
import at.lukas.sbhome.core.ui.ZIEL_MODUL
import at.lukas.sbhome.core.ui.ZIEL_SEITE
import at.lukas.sbhome.notizen.EingangLogik
import at.lukas.sbhome.notizen.Notiz
import at.lukas.sbhome.notizen.NotizAenderungen
import at.lukas.sbhome.notizen.NotizLogik
import at.lukas.sbhome.notizen.NotizModul
import at.lukas.sbhome.notizen.NotizSpeicher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant

/**
 * Schnellnotiz: ein Blatt über der offenen App, vom Launcher-Symbol, dem Kurzbefehl oder „Teilen → Notiz“.
 * Was darin steht, wird immer gespeichert, auch beim Zurückgehen oder Wechseln der App. Verwerfen geht
 * durch Leeren des Texts.
 */
class SchnellnotizActivity : ComponentActivity() {
    private var eingang = EingangLogik.Geteilt("", "", "", "")
    private var text by mutableStateOf(TextFieldValue())
    private var fertig = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent?.action == Intent.ACTION_SEND) {
            // Nicht jede App schickt einfachen Text; getCharSequenceExtra nimmt auch formatierten.
            eingang = EingangLogik.geteilt(
                intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty(),
                intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString().orEmpty(),
            )
        }
        val start = savedInstanceState?.getString(TEXT) ?: eingang.text
        text = TextFieldValue(start, TextRange(start.length))
        setContent { SbHomeTheme { Blatt() } }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(TEXT, text.text)
    }

    /** Home-Taste, Anruf, andere App: nichts verlieren. Beim Drehen lebt das Blatt weiter. */
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && !fertig) speichern(merker = false)
    }

    /** Speichert und schließt. Liefert die Id, oder null, wenn nichts zu speichern war. */
    private fun speichern(merker: Boolean): String? {
        if (fertig) return null
        fertig = true
        val inhalt = EingangLogik.alsMarkdown(text.text)
        finish()
        if (inhalt.isBlank() && eingang.leer) return null
        val jetzt = Instant.now()
        val roh = Notiz(
            id = AbgleichLogik.neueId(), titel = eingang.titel, text = inhalt, erstelltAm = jetzt, geaendertAm = jetzt,
            quelleTitel = eingang.quelleTitel, quelleUrl = eingang.quelleUrl,
        )
        val notiz = if (merker) NotizLogik.merker(roh, true, jetzt) else roh
        val app = applicationContext
        NotizAenderungen.hintergrund.launch {
            ProfilSpeicher(app).profil.first()?.let { NotizSpeicher.von(app).fuerProfil(it) }
            NotizAenderungen(app).anlegen(notiz)
        }
        Toast.makeText(app, if (merker) "Merker gespeichert, ${NotizLogik.MERKER_TAGE} Tage" else "Notiz gespeichert", Toast.LENGTH_SHORT).show()
        return notiz.id
    }

    /** Weiterschreiben im großen Editor, mit Formaten und Tabellen. */
    private fun imEditor() {
        val id = speichern(merker = false) ?: return
        val app = packageManager.getLaunchIntentForPackage(packageName) ?: return
        startActivity(app.putExtra(ZIEL_MODUL, NotizModul.id).putExtra(ZIEL_SEITE, NotizModul.ZIEL_NOTIZ + id))
    }

    @Composable
    private fun Blatt() {
        BackHandler { speichern(merker = false) }
        val fokus = remember { FocusRequester() }
        LaunchedEffect(Unit) { fokus.requestFocus() }
        Box(
            Modifier.fillMaxSize().background(Color(0x66000000))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClickLabel = "Speichern und schließen") { speichern(merker = false) }
                .statusBarsPadding(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .background(Farben.Blatt)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (eingang.quelleUrl.isNotEmpty()) {
                    Text(
                        "Quelle: " + eingang.quelleTitel.ifEmpty { eingang.quelleUrl },
                        style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(Modifier.fillMaxWidth()) {
                    if (text.text.isEmpty()) Text("Notiz", style = MaterialTheme.typography.bodyLarge, color = Farben.TextLeise)
                    BasicTextField(
                        value = text,
                        onValueChange = { text = it },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = Farben.Tinte),
                        cursorBrush = SolidColor(NotizModul.farbe),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp, max = 280.dp).focusRequester(fokus),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val leer = text.text.isBlank() && eingang.leer
                    TextButton(onClick = ::imEditor, enabled = !leer) { Text("Editor", color = if (leer) Farben.TextLeise else Farben.Tinte) }
                    Box(Modifier.weight(1f))
                    OutlinedButton(onClick = { speichern(merker = true) }, enabled = !leer) { Text("Merker, ${NotizLogik.MERKER_TAGE} Tage") }
                    Button(onClick = { speichern(merker = false) }, colors = ButtonDefaults.buttonColors(containerColor = NotizModul.flaeche, contentColor = Farben.AufFarbe)) { Text("Fertig") }
                }
            }
        }
    }

    private companion object {
        const val TEXT = "text"
    }
}
