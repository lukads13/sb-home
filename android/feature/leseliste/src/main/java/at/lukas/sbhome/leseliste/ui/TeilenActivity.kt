package at.lukas.sbhome.leseliste.ui

import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.SbHomeTheme
import at.lukas.sbhome.core.daten.HeimserverKonto
import android.content.Intent
import android.os.Bundle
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.Row
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import at.lukas.sbhome.leseliste.Bereich
import at.lukas.sbhome.leseliste.Eintrag
import at.lukas.sbhome.leseliste.LeseLogik
import at.lukas.sbhome.leseliste.LeseAbgleich
import at.lukas.sbhome.leseliste.LeseSpeicher
import at.lukas.sbhome.leseliste.Status
import java.time.LocalDate

/** „Teilen → Bibliothek“: nimmt einen Link aus jeder App auf, auch ohne Verbindung zum Pi. Videos erkennt sie an der Adresse. */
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
                            Meldung("Darin ist kein Link", "Teile eine Webseite oder ein Video, dann landet es in deiner Bibliothek.") { finish() }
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
                Meldung("Erst anmelden", "Öffne SB Home und melde dich in den Einstellungen am Heimserver an. Die Anmeldung gilt für alle Module.") { fertig() }
                return
            }
            vorhanden != null -> {
                val v = vorhanden!!
                Meldung(
                    "Schon in deiner Bibliothek",
                    "„${LeseLogik.anzeigeTitel(v)}“ steht dort unter „${LeseLogik.bereichVon(v).text} › ${LeseLogik.anzeigeStatus(v)}“.",
                ) { fertig() }
                return
            }
        }
        // Neu ist der Backlog: Geteiltes landet ohne Rückfrage dort, die Kategorie schlägt die App vor.
        // Ob Lesen oder Video, erkennt die App an der Adresse; die Karte danach lässt es umstellen.
        var gespeichert by remember { mutableStateOf<Eintrag?>(null) }
        val scope = rememberCoroutineScope()
        gespeichert?.let { e ->
            Gespeichert(
                e = e,
                umstellen = {
                    scope.launch {
                        // Frisch lesen: Vielleicht ist der Eintrag schon beim Heimserver angelegt.
                        val jetzt = speicher.eintrag(e.id) ?: e
                        val anders = if (LeseLogik.bereichVon(jetzt) == Bereich.Videos) Bereich.Lesen else Bereich.Videos
                        val neu = LeseLogik.verschieben(jetzt, anders)
                        LeseAbgleich.eintragAendern(applicationContext, neu)
                        gespeichert = neu
                    }
                },
                fertig = fertig,
            )
            return
        }
        LaunchedEffect(url, "speichern") {
            val heute = LocalDate.now()
            // Der Vorschlag folgt Umbenennungen; gibt es die Kategorie nicht mehr, bleibt sie leer.
            val speicher = LeseSpeicher.von(applicationContext)
            val vorhanden = LeseLogik.kategorien(LeseLogik.listeLesen(speicher.meta(KATEGORIEN_LISTE)), speicher.eintraege())
            val umbenannt = LeseLogik.umbenanntLesen(speicher.meta(KATEGORIEN_UMBENANNT))
            val kategorie = LeseLogik.vorschlagFolgen(LeseLogik.kategorieVorschlag(url, titel), umbenannt, vorhanden)
            val e = Eintrag(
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
            )
            LeseAbgleich.eintragAendern(applicationContext, e)
            gespeichert = e
        }
    }

    /** Karte nach dem Speichern: wohin es kam, mit „Doch unter …“. Schließt sich nach ein paar Sekunden. */
    @Composable
    private fun Gespeichert(e: Eintrag, umstellen: () -> Unit, fertig: () -> Unit) {
        val bereich = LeseLogik.bereichVon(e)
        LaunchedEffect(e.art) {
            delay(4000)
            fertig()
        }
        Text("In der Bibliothek gespeichert", style = MaterialTheme.typography.titleLarge)
        Text(
            "${bereich.text} › Neu" + (e.kategorie.takeIf { it.isNotBlank() }?.let { ", Kategorie $it" }.orEmpty()),
            style = MaterialTheme.typography.bodyLarge,
            color = Farben.TextLeise,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = umstellen) {
                Text(if (bereich == Bereich.Videos) "Doch unter Lesen" else "Doch unter Videos", color = Farben.Tinte)
            }
            Button(onClick = fertig, colors = ButtonDefaults.buttonColors(containerColor = Farben.Tinte)) { Text("Fertig") }
        }
    }
}
