package at.lukas.sbhome.leseliste.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Rect
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import at.lukas.sbhome.leseliste.Artikel
import at.lukas.sbhome.leseliste.Eintrag
import at.lukas.sbhome.leseliste.LeseFarben
import at.lukas.sbhome.leseliste.LeseLogik
import at.lukas.sbhome.leseliste.LeseSeite

/**
 * Zeigt den gespeicherten Artikel als HTML. Die Seite wird pro Artikel einmal geladen;
 * Farben, Schriftgröße und Markierungen ändert ein kurzer Skript-Aufruf ohne Neuladen.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun ArtikelWebView(
    eintrag: Eintrag,
    artikel: Artikel,
    farben: LeseFarben,
    groesse: Int,
    zitate: List<String>,
    markieren: (String) -> Unit,
    markierungAntippen: (String) -> Unit,
    fortschritt: (Float) -> Unit,
    /** Bei jedem Rollen: wie weit, und ob Kopf und Leiste zu sehen sein sollen. */
    stelle: (Float, Boolean) -> Unit,
    link: (String) -> Unit,
    start: Float = 0f,
    modifier: Modifier = Modifier,
) {
    val aktuellMarkieren by rememberUpdatedState(markieren)
    val aktuellAntippen by rememberUpdatedState(markierungAntippen)
    val aktuellFortschritt by rememberUpdatedState(fortschritt)
    val aktuelleStelle by rememberUpdatedState(stelle)
    val aktuellLink by rememberUpdatedState(link)
    var geladen by remember { mutableStateOf(false) }
    var ansicht by remember { mutableStateOf<WebView?>(null) }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            LeseWebView(context) { w ->
                // „Markieren“ im Auswahlmenü: den gewählten Text holen, die Auswahl aufheben
                w.evaluateJavascript(LeseSeite.AUSWAHL_AUFRUF) { ergebnis ->
                    val text = runCatching { LeseLogik.json.decodeFromString<String>(ergebnis) }.getOrNull().orEmpty()
                    if (text.isNotBlank()) aktuellMarkieren(text)
                }
            }.apply {
                setBackgroundColor(AndroidColor.TRANSPARENT)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = false
                settings.allowContentAccess = false
                settings.setSupportZoom(false)
                val haupt = Handler(Looper.getMainLooper())
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun markierung(zitat: String) {
                            haupt.post { aktuellAntippen(zitat) }
                        }

                        @JavascriptInterface
                        fun fortschritt(anteil: Float) {
                            haupt.post { aktuellFortschritt(anteil) }
                        }

                        @JavascriptInterface
                        fun stelle(anteil: Float, leiste: Boolean) {
                            haupt.post { aktuelleStelle(anteil, leiste) }
                        }
                    },
                    "Leseliste",
                )
                webViewClient = object : WebViewClient() {
                    // Links öffnen im Browser, nie in der Leseansicht
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        val ziel = request.url.toString()
                        if (ziel.startsWith("http")) haupt.post { aktuellLink(ziel) }
                        return true
                    }

                    override fun onPageFinished(view: WebView, url: String?) {
                        geladen = true
                    }
                }
                ansicht = this
            }
        },
        onRelease = { it.destroy() },
    )

    // Neue Seite nur, wenn ein anderer Artikel kommt
    LaunchedEffect(ansicht, eintrag.id, artikel.html) {
        val w = ansicht ?: return@LaunchedEffect
        geladen = false
        w.loadDataWithBaseURL(
            "file:///android_res/",
            LeseSeite.html(LeseLogik.anzeigeTitel(eintrag), eintrag.seite, artikel.html, farben, groesse, start),
            "text/html",
            "utf-8",
            null,
        )
    }
    LaunchedEffect(ansicht, geladen, farben, groesse) {
        if (geladen) ansicht?.evaluateJavascript(LeseSeite.einstellenAufruf(farben, groesse), null)
    }
    LaunchedEffect(ansicht, geladen, zitate) {
        if (geladen) ansicht?.evaluateJavascript(LeseSeite.markierenAufruf(zitate), null)
    }
}

/** WebView, die im Auswahlmenü von Android zusätzlich „Markieren“ anbietet. */
private class LeseWebView(context: Context, private val markieren: (WebView) -> Unit) : WebView(context) {
    override fun startActionMode(callback: ActionMode.Callback, type: Int): ActionMode? =
        super.startActionMode(MitMarkieren(callback), type)

    override fun startActionMode(callback: ActionMode.Callback): ActionMode? =
        super.startActionMode(MitMarkieren(callback))

    private inner class MitMarkieren(private val innen: ActionMode.Callback) : ActionMode.Callback2() {
        override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
            val ok = innen.onCreateActionMode(mode, menu)
            menu.add(Menu.NONE, MARKIEREN, 0, "Markieren").setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
            return ok
        }

        override fun onPrepareActionMode(mode: ActionMode, menu: Menu): Boolean = innen.onPrepareActionMode(mode, menu)

        override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean {
            if (item.itemId != MARKIEREN) return innen.onActionItemClicked(mode, item)
            markieren(this@LeseWebView)
            mode.finish()
            return true
        }

        override fun onDestroyActionMode(mode: ActionMode) = innen.onDestroyActionMode(mode)

        override fun onGetContentRect(mode: ActionMode, view: View, outRect: Rect) {
            if (innen is ActionMode.Callback2) innen.onGetContentRect(mode, view, outRect)
            else super.onGetContentRect(mode, view, outRect)
        }
    }

    private companion object {
        const val MARKIEREN = 0x5B10
    }
}
