package at.lukas.sbhome.leseliste.ui

import android.annotation.SuppressLint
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
import at.lukas.sbhome.leseliste.LeseLogik
import at.lukas.sbhome.leseliste.LeseSeite

/**
 * Zeigt den gespeicherten Artikel als HTML. Die Seite wird pro Artikel einmal geladen;
 * hell/dunkel, Schriftgröße und Markierungen ändert ein kurzer Skript-Aufruf ohne Neuladen.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun ArtikelWebView(
    eintrag: Eintrag,
    artikel: Artikel,
    dunkel: Boolean,
    groesse: Int,
    zitate: List<String>,
    absatz: (String) -> Unit,
    link: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val aktuellAbsatz by rememberUpdatedState(absatz)
    val aktuellLink by rememberUpdatedState(link)
    var geladen by remember { mutableStateOf(false) }
    var ansicht by remember { mutableStateOf<WebView?>(null) }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(AndroidColor.TRANSPARENT)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = false
                settings.allowContentAccess = false
                settings.setSupportZoom(false)
                val haupt = Handler(Looper.getMainLooper())
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun absatz(text: String) {
                            haupt.post { performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); aktuellAbsatz(text) }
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
            LeseSeite.html(LeseLogik.anzeigeTitel(eintrag), eintrag.seite, artikel.html, dunkel, groesse),
            "text/html",
            "utf-8",
            null,
        )
    }
    LaunchedEffect(ansicht, geladen, dunkel, groesse) {
        if (geladen) ansicht?.evaluateJavascript(LeseSeite.einstellenAufruf(dunkel, groesse), null)
    }
    LaunchedEffect(ansicht, geladen, zitate) {
        if (geladen) ansicht?.evaluateJavascript(LeseSeite.markierenAufruf(zitate), null)
    }
}
