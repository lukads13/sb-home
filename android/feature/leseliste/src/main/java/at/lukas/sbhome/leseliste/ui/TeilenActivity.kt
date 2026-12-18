package at.lukas.sbhome.leseliste.ui

import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.SbHomeTheme
import at.lukas.sbhome.core.daten.HeimserverKonto
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import at.lukas.sbhome.leseliste.Eintrag
import at.lukas.sbhome.leseliste.LeseLogik
import at.lukas.sbhome.leseliste.LeseAbgleich
import at.lukas.sbhome.leseliste.LeseSpeicher
import at.lukas.sbhome.leseliste.Status
import java.time.LocalDate

/** „Teilen → Leseliste“: nimmt einen Link aus jeder App auf, auch ohne Verbindung zum Pi. */
class TeilenActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = intent?.takeIf { it.action == Intent.ACTION_SEND }?.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        val betreff = intent?.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty()
        val url = LeseLogik.urlAusText(text)
        // Manche Apps schicken „Titel https://…“ statt eines Betreffs.
        val titel = betreff.ifBlank { url?.let { text.replace(it, "").trim().trim('-', '|', ':').trim() }.orEmpty() }
        setContent {
            SbHomeTheme {
                Box(Modifier.fillMaxSize().background(Color(0x66000000)).clickable { finish() }, contentAlignment = Alignment.BottomCenter) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                            .background(Farben.Weiss)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                            .navigationBarsPadding()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (url == null) {
                            Meldung("Darin ist kein Link", "Teile eine Webseite oder ein Video, dann landet es in deiner Leseliste.") { finish() }
                        } else {
                            Aufnehmen(url, titel, fertig = { finish() })
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Meldung(titel: String, text: String, ok: () -> Unit) {
        Text(titel, style = MaterialTheme.typography.titleLarge)
        Text(text, style = MaterialTheme.typography.bodyLarge, color = Farben.TextLeise)
        Button(onClick = ok, colors = ButtonDefaults.buttonColors(containerColor = Farben.Tinte)) { Text("Schließen") }
    }

    @Composable
    private fun Aufnehmen(url: String, titel: String, fertig: () -> Unit) {
        val speicher = remember { LeseSpeicher.von(applicationContext) }
        var angemeldet by remember { mutableStateOf<Boolean?>(null) }
        var vorhanden by remember { mutableStateOf<Eintrag?>(null) }
        LaunchedEffect(url) {
            angemeldet = HeimserverKonto(applicationContext).lesen() != null
            vorhanden = speicher.eintragNachUrl(url)
        }
        when {
            angemeldet == null -> return
            angemeldet == false -> {
                Meldung("Erst anmelden", "Öffne SB Home, geh auf Mehr und dann Leseliste, und melde dich einmal an.") { fertig() }
                return
            }
            vorhanden != null -> {
                Meldung("Schon in deiner Leseliste", "„${LeseLogik.anzeigeTitel(vorhanden!!)}“ steht dort unter „${vorhanden!!.status}“.") { fertig() }
                return
            }
        }
        // Neu ist der Backlog: Geteiltes landet ohne Rückfrage dort, die Kategorie schlägt die App vor.
        // Ändern lässt sich beides später in der Liste.
        LaunchedEffect(url, "speichern") {
            val heute = LocalDate.now()
            // Der Vorschlag folgt Umbenennungen; gibt es die Kategorie nicht mehr, bleibt sie leer.
            val speicher = LeseSpeicher.von(applicationContext)
            val vorhanden = LeseLogik.kategorien(LeseLogik.listeLesen(speicher.meta(KATEGORIEN_LISTE)), speicher.eintraege())
            val umbenannt = LeseLogik.umbenanntLesen(speicher.meta(KATEGORIEN_UMBENANNT))
            val kategorie = LeseLogik.vorschlagFolgen(LeseLogik.kategorieVorschlag(url, titel), umbenannt, vorhanden)
            LeseAbgleich.eintragAendern(
                applicationContext,
                Eintrag(
                    id = LeseLogik.neueId(),
                    url = url,
                    titel = titel,
                    seite = LeseLogik.seiteAusUrl(url),
                    art = if (LeseLogik.istVideo(url)) "Video" else "Artikel",
                    kategorie = kategorie.orEmpty(),
                    status = Status.Neu.text,
                    gespeichert = LeseLogik.pbDatum(heute),
                    neu = true,
                    titelVorlaeufig = true,
                ),
            )
            val wo = kategorie?.let { " ($it)" }.orEmpty()
            Toast.makeText(applicationContext, "In der Leseliste unter Neu gespeichert$wo", Toast.LENGTH_SHORT).show()
            fertig()
        }
    }
}
