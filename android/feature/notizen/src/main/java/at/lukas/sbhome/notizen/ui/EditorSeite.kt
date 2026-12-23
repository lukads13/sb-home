package at.lukas.sbhome.notizen.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.inputmethod.InputMethodManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Kopf
import at.lukas.sbhome.core.ui.MenueEintrag
import at.lukas.sbhome.notizen.Notiz
import at.lukas.sbhome.notizen.NotizLogik
import at.lukas.sbhome.notizen.Ort
import kotlinx.serialization.json.JsonPrimitive
import java.time.Instant

/** Eine offene Notiz. Gespeichert wird beim Tippen von selbst. */
@Composable
internal fun EditorSeite(modifier: Modifier, z: NotizZustand, e: EditorStand, vm: NotizViewModel) {
    val context = LocalContext.current
    val n = z.offen
    val jetzt = jetzt()
    var labels by remember { mutableStateOf(false) }
    if (labels && n != null) LabelBlatt(n.id, z, vm) { labels = false }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { vm.festhalten() }

    // Unter der Seite liegt die Leiste der App. Die Tastatur verdeckt sie zuerst, also zählt nur der Rest.
    val dichte = LocalDensity.current
    var unten by remember { mutableIntStateOf(0) }
    val tastatur = (WindowInsets.ime.getBottom(dichte) - unten).coerceAtLeast(0)
    Column(
        modifier.fillMaxSize().background(Farben.Weiss)
            .onGloballyPositioned { unten = (it.findRootCoordinates().size.height - it.boundsInWindow().bottom).toInt().coerceAtLeast(0) }
            .padding(bottom = with(dichte) { tastatur.toDp() }),
    ) {
        Kopf(
            "Notiz",
            unter = n?.let { listOfNotNull(statusText(it, jetzt), NotizLogik.teilText(it, z.ansicht.ich, z.ansicht.profil)).joinToString(" · ").ifEmpty { null } },
            zurueck = vm::schliessen,
            menue = if (n == null) emptyList() else notizMenue(n, vm) + MenueEintrag("Labels …") { labels = true },
            einstellungen = null,
        )
        Leiste(z, vm)
        if (n != null && (n.quelleUrl.isNotEmpty() || n.quelleTitel.isNotEmpty())) {
            Text(
                "Quelle: " + n.quelleTitel.ifEmpty { n.quelleUrl },
                style = MaterialTheme.typography.bodyMedium,
                color = Farben.TextLeise,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().background(Farben.Nebel)
                    .then(if (n.quelleUrl.isEmpty()) Modifier else Modifier.clickable(onClickLabel = "Quelle öffnen") { linkOeffnen(context, n.quelleUrl) })
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            )
        }
        // Je Notiz ein eigener Editor, damit „Rückgängig“ nicht in die vorige Notiz reicht
        key(e.id) {
            NotizEditor(
                e,
                aktuellerText = { vm.fuerEditor(e.id) ?: (e.titel to e.text) },
                geaendert = { titel, text -> vm.geaendert(e.id, titel, text) },
                link = { linkOeffnen(context, it) },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
        HinweisLeiste(z, vm)
    }
}

private fun statusText(n: Notiz, jetzt: Instant): String? = when {
    NotizLogik.ort(n, jetzt) == Ort.Archiv -> "Archiviert"
    n.merkerBis != null -> "Merker, " + NotizLogik.merkerText(n.merkerBis, jetzt)
    n.nachschlagen -> "Nachschlagen"
    else -> null
}

/** Links aus Notizen öffnen im Browser, Adressen in Mail und Telefon. Anderes (z. B. intent:) nicht. */
private fun linkOeffnen(context: Context, adresse: String) {
    val uri = Uri.parse(adresse)
    if (uri.scheme?.lowercase() !in setOf("http", "https", "mailto", "tel")) return
    runCatching { context.startActivity(Intent(if (uri.scheme == "tel") Intent.ACTION_DIAL else Intent.ACTION_VIEW, uri)) }
}

/**
 * Der Text-Editor in einer WebView (gebaut aus web/notiz-editor). Er lädt nichts aus dem Netz;
 * die Adresse file:///android_res/ gibt ihm nur die Schrift der App.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun NotizEditor(
    e: EditorStand,
    aktuellerText: () -> Pair<String, String>,
    geaendert: (String, String) -> Unit,
    link: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val textHolen by rememberUpdatedState(aktuellerText)
    val melden by rememberUpdatedState(geaendert)
    val oeffnen by rememberUpdatedState(link)
    var bereit by remember { mutableStateOf(false) }
    var ansicht by remember { mutableStateOf<WebView?>(null) }
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(AndroidColor.WHITE)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = false
                settings.allowContentAccess = false
                settings.blockNetworkLoads = true
                settings.setSupportZoom(false)
                val haupt = Handler(Looper.getMainLooper())
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun geaendert(titel: String, text: String) {
                            haupt.post { melden(titel, text) }
                        }

                        @JavascriptInterface
                        fun linkOeffnen(adresse: String) {
                            haupt.post { oeffnen(adresse) }
                        }

                        @JavascriptInterface
                        fun bereit() {
                            haupt.post { bereit = true }
                        }
                    },
                    "NotizApp",
                )
                webViewClient = object : WebViewClient() {
                    // Der Editor verlässt seine Seite nie; Links gehen über linkOeffnen.
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true
                }
                val html = context.assets.open("notiz-editor.html").use { it.readBytes().toString(Charsets.UTF_8) }
                loadDataWithBaseURL("file:///android_res/", html, "text/html", "utf-8", null)
                ansicht = this
            }
        },
        // Bei langen Notizen meldet der Editor verzögert; vor dem Schließen noch einmal nachfragen.
        onRelease = { w -> w.evaluateJavascript("window.notiz && notiz.jetzt()") { w.destroy() } },
    )
    LaunchedEffect(ansicht, bereit, e.ladung) {
        val w = ansicht ?: return@LaunchedEffect
        if (!bereit) return@LaunchedEffect
        val (titel, text) = textHolen()
        val neu = e.neu && titel.isEmpty() && text.isEmpty()
        w.evaluateJavascript("notiz.laden(${js(titel)}, ${js(text)}, $neu)", null)
        // Ohne Fokus für die WebView geht die Tastatur nicht auf
        if (neu) {
            w.requestFocus()
            w.context.getSystemService(InputMethodManager::class.java).showSoftInput(w, 0)
        }
    }
}

/** Als JavaScript-Zeichenkette. JSON reicht dafür, bis auf die Zeilentrenner U+2028 und U+2029. */
internal fun js(text: String): String = JsonPrimitive(text).toString().replace("\u2028", "\\u2028").replace("\u2029", "\\u2029")
