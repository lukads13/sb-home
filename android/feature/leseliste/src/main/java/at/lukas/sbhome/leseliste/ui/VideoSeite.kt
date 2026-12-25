package at.lukas.sbhome.leseliste.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Kopf
import at.lukas.sbhome.leseliste.Eintrag
import at.lukas.sbhome.leseliste.LeseLogik
import at.lukas.sbhome.leseliste.Notiz
import at.lukas.sbhome.leseliste.VideoLogik
import at.lukas.sbhome.leseliste.VideoQuelle
import at.lukas.sbhome.leseliste.VideoStand

private val Dunkel = Color(0xFF0B1220)
private val TextHell = Color(0xFFE5E7EB)
private val TextGedaempft = Color(0xFF9CA3AF)

/** Hält die WebView des Players, damit die Seite beim Verlassen die Stelle abfragen kann. */
private class PlayerHalter {
    var ansicht: WebView? = null
    private val haupt = Handler(Looper.getMainLooper())

    /** Fragt die Stelle ab. Antwortet die Seite nicht binnen kurzer Zeit, kommt null. */
    fun standHolen(fertig: (VideoStand?) -> Unit) {
        val w = ansicht ?: return fertig(null)
        var erledigt = false
        val einmal = { s: VideoStand? -> if (!erledigt) { erledigt = true; fertig(s) } }
        haupt.postDelayed({ einmal(null) }, 700)
        w.evaluateJavascript(VideoLogik.STAND_AUFRUF) { antwort -> einmal(VideoLogik.standLesen(antwort)) }
    }

    fun springen(sekunden: Double) {
        ansicht?.evaluateJavascript(VideoLogik.springenAufruf(sekunden), null)
    }

    fun pause() {
        ansicht?.evaluateJavascript(PAUSE, null)
    }

    private companion object {
        const val PAUSE = "try{player.pauseVideo()}catch(e){}try{p.pause()}catch(e){}try{document.querySelector('video').pause()}catch(e){}"
    }
}

/**
 * Video in der App: YouTube und Vimeo im eingebetteten Player, andere Seiten (etwa TED) als Originalseite.
 * Beim Zurückgehen, bei Pause und alle paar Sekunden beim Abspielen merkt sich die App die Stelle.
 */
@Composable
internal fun VideoSeite(
    modifier: Modifier,
    e: Eintrag,
    start: Double,
    notiz: Notiz?,
    standMerken: (VideoStand) -> Unit,
    notizSpeichern: (List<String>, String) -> Unit,
    notizTeilen: (Notiz) -> Unit,
    fertigGeschaut: () -> Unit,
    schliessen: () -> Unit,
) {
    val context = LocalContext.current
    val zwischenablage = LocalClipboardManager.current
    val quelle = remember(e.url) { VideoLogik.quelle(e.url) }
    val halter = remember { PlayerHalter() }
    var zuletzt by remember { mutableStateOf<VideoStand?>(null) }
    var zuEnde by remember { mutableStateOf(false) }
    var notizOffen by remember { mutableStateOf(false) }
    var gemerkt by remember { mutableStateOf<String?>(null) }
    var vollbild by remember { mutableStateOf<Pair<View, WebChromeClient.CustomViewCallback>?>(null) }
    val merken by rememberUpdatedState(standMerken)

    fun mitStand(danach: (VideoStand?) -> Unit) = halter.standHolen { s ->
        (s ?: zuletzt)?.let { merken(it); zuletzt = it }
        danach(s ?: zuletzt)
    }

    val zurueck: () -> Unit = {
        if (vollbild != null) vollbild?.second?.onCustomViewHidden()
        else mitStand { schliessen() }
    }
    BackHandler { zurueck() }

    // App geht in den Hintergrund: Stelle merken und anhalten
    val lebenszyklus = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lebenszyklus) {
        val beobachter = LifecycleEventObserver { _, ereignis ->
            if (ereignis == Lifecycle.Event.ON_PAUSE) {
                mitStand { }
                halter.ansicht?.onPause()
            } else if (ereignis == Lifecycle.Event.ON_RESUME) {
                halter.ansicht?.onResume()
            }
        }
        lebenszyklus.addObserver(beobachter)
        onDispose { lebenszyklus.removeObserver(beobachter) }
    }

    // Vollbild im Querformat, solange das Video groß gezeigt wird
    val activity = context.findActivity()
    DisposableEffect(vollbild != null) {
        if (vollbild != null) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }

    Box(modifier.fillMaxSize().background(Dunkel)) {
        Column(Modifier.fillMaxSize()) {
            Kopf(titel = e.seite.ifBlank { "Video" }, zurueck = zurueck, grund = Dunkel, schrift = Farben.AufDunkel)
            PlayerWebView(
                eintrag = e,
                quelle = quelle,
                start = start,
                halter = halter,
                stand = { s -> zuletzt = s; merken(s) },
                ende = { zuEnde = true },
                vollbildAn = { v, cb -> vollbild = v to cb },
                vollbildAus = { vollbild = null },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            Column(
                Modifier.fillMaxWidth().background(Dunkel).navigationBarsPadding().padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
            ) {
                Text(
                    LeseLogik.anzeigeTitel(e),
                    color = TextHell,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val info = VideoLogik.standText(zuletzt)
                    ?: if (quelle == VideoQuelle.Seite) "Originalseite in der App. Die Stelle merkt sich die App, wenn die Seite ein normales Video zeigt." else null
                if (info != null) Text(info, color = TextGedaempft, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
                zuletzt?.takeIf { it.dauer > 0 }?.let { s ->
                    Box(Modifier.padding(top = 8.dp, end = 8.dp).fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF374151))) {
                        Box(Modifier.fillMaxWidth(s.anteil).height(3.dp).background(Farben.LeselisteHell))
                    }
                }
                val gedanke = notiz?.gedanke.orEmpty()
                if (gedanke.isNotBlank()) {
                    TextMitZeiten(
                        gedanke,
                        farbe = TextHell,
                        zeitFarbe = Farben.LeselisteHell,
                        springen = { sek -> halter.springen(sek) },
                        maxZeilen = 4,
                        modifier = Modifier.padding(top = 8.dp, end = 8.dp),
                    )
                }
                gemerkt?.let { Text(it, color = Farben.LeselisteHell, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp)) }
                if (zuEnde) {
                    Text("Fertig geschaut?", color = TextHell, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp))
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Button(
                        onClick = { mitStand { fertigGeschaut(); schliessen() } },
                        colors = ButtonDefaults.buttonColors(containerColor = Farben.LeselisteHell, contentColor = Farben.AufFarbe),
                    ) { Text(if (zuEnde) "Ja, fertig" else "Fertig geschaut") }
                    if (zuEnde) {
                        TextButton(onClick = { zuEnde = false }) { Text("Noch nicht", color = TextHell) }
                    } else {
                        TextButton(onClick = {
                            halter.pause()
                            mitStand { s -> aufDemFernseher(context, e.url, s?.sekunden ?: 0.0) }
                        }) { Text("Fernseher", color = TextHell) }
                        TextButton(onClick = { zwischenablage.setText(AnnotatedString(e.url)) }) { Text("Link", color = TextHell) }
                    }
                }
                if (!zuEnde) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    // „Stelle merken“: die Zeit landet als neue Zeile in der Notiz, ohne das Video anzuhalten.
                    TextButton(onClick = {
                        mitStand { s ->
                            val sek = s?.sekunden ?: return@mitStand
                            notizSpeichern(notiz?.zitate.orEmpty(), VideoLogik.zeitAnhaengen(notiz?.gedanke.orEmpty(), sek))
                            gemerkt = "${VideoLogik.zeitText(sek)} in der Notiz gemerkt."
                        }
                    }) { Text("Stelle merken", color = Farben.LeselisteHell) }
                    TextButton(onClick = { halter.pause(); mitStand { notizOffen = true } }) { Text("Notiz", color = TextHell) }
                }
            }
        }
        if (notizOffen) {
            NotizBearbeiten(
                e = e,
                notiz = notiz,
                video = true,
                zeitVorschlag = zuletzt?.sekunden ?: 0.0,
                speichern = notizSpeichern,
                teilen = notizTeilen,
                schliessen = { notizOffen = false },
            )
        }
        vollbild?.let { (ansicht, _) ->
            AndroidView(factory = { ansicht }, modifier = Modifier.fillMaxSize().background(Color.Black))
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun PlayerWebView(
    eintrag: Eintrag,
    quelle: VideoQuelle,
    start: Double,
    halter: PlayerHalter,
    stand: (VideoStand) -> Unit,
    ende: () -> Unit,
    vollbildAn: (View, WebChromeClient.CustomViewCallback) -> Unit,
    vollbildAus: () -> Unit,
    modifier: Modifier,
) {
    val aktuellStand by rememberUpdatedState(stand)
    val aktuellEnde by rememberUpdatedState(ende)
    val aktuellAn by rememberUpdatedState(vollbildAn)
    val aktuellAus by rememberUpdatedState(vollbildAus)
    val eingebettet = quelle is VideoQuelle.YouTube || quelle is VideoQuelle.Vimeo
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(AndroidColor.BLACK)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowContentAccess = false
                settings.allowFileAccess = false
                val haupt = Handler(Looper.getMainLooper())
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun stand(sekunden: Double, dauer: Double) {
                            if (!sekunden.isNaN()) haupt.post { aktuellStand(VideoStand(sekunden, if (dauer.isFinite()) dauer else 0.0)) }
                        }

                        @JavascriptInterface
                        fun ende() {
                            haupt.post { aktuellEnde() }
                        }
                    },
                    "Bibliothek",
                )
                webChromeClient = object : WebChromeClient() {
                    override fun onShowCustomView(view: View, callback: CustomViewCallback) = aktuellAn(view, callback)
                    override fun onHideCustomView() = aktuellAus()
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        // Im eingebetteten Player öffnen Links (etwa „Auf YouTube ansehen“) außerhalb.
                        if (eingebettet && request.isForMainFrame) {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, request.url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            return true
                        }
                        return !request.url.scheme.orEmpty().startsWith("http")
                    }

                    override fun onPageFinished(view: WebView, url: String?) {
                        if (!eingebettet) view.evaluateJavascript(VideoLogik.seitenSkript(start), null)
                    }
                }
                if (eingebettet) {
                    loadDataWithBaseURL("${VideoLogik.HERKUNFT}/", VideoLogik.playerHtml(quelle, start), "text/html", "utf-8", null)
                } else {
                    loadUrl(eintrag.url)
                }
                halter.ansicht = this
            }
        },
        onRelease = {
            halter.ansicht = null
            it.destroy()
        },
    )
}

/**
 * YouTube-Videos gehen an die YouTube-App, an der gemerkten Stelle; dort auf Cast tippen.
 * Andere Videos öffnen in der App der Seite oder im Browser.
 */
internal fun aufDemFernseher(context: Context, url: String, sekunden: Double) {
    val ziel = Uri.parse(VideoLogik.fernsehLink(url, sekunden))
    val intent = Intent(Intent.ACTION_VIEW, ziel)
    if (VideoLogik.quelle(url) is VideoQuelle.YouTube) {
        try {
            context.startActivity(Intent(intent).setPackage("com.google.android.youtube"))
            return
        } catch (_: ActivityNotFoundException) {
            // keine YouTube-App: normal öffnen
        }
    }
    runCatching { context.startActivity(intent) }
}

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}
