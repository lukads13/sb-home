package at.lukas.sbhome.leseliste

/**
 * Baut die Seite für die WebView der Leseansicht: Titel, Quelle und der gespeicherte Artikel,
 * dazu Schrift, hell/dunkel und ein kleines Skript fürs Markieren.
 *
 * Das Skript ruft `Leseliste.absatz(text)` auf, wenn ein Absatz lange gedrückt wird, und kennt
 * `einstellen(dunkel, groesse)` und `markieren([zitate])` für Änderungen ohne Neuladen.
 */
object LeseSeite {
    fun html(titel: String, seite: String, inhalt: String, dunkel: Boolean, groesse: Int): String {
        val e = ArtikelAufbereitung::escape
        return """<!DOCTYPE html>
<html lang="de"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<style>
@font-face { font-family: Atkinson; src: url('file:///android_res/font/atkinson_next.ttf'); font-weight: 200 800; }
:root { --groesse: ${groesse}px; --hinter: #FFFFFF; --schrift: #14213D; --leise: #4A5672; --linie: #DCE2EA; --mark: #F3E3F1; --link: #8E3A86; }
html.dunkel { --hinter: #111827; --schrift: #E5E7EB; --leise: #9CA3AF; --linie: #374151; --mark: #4A2346; --link: #E9A8E1; }
html, body { margin: 0; background: var(--hinter); color: var(--schrift); }
body { font-family: Atkinson, sans-serif; font-size: var(--groesse); line-height: 1.6; padding: 18px 20px 40px;
  overflow-wrap: break-word; -webkit-user-select: none; user-select: none; -webkit-touch-callout: none; }
h1.titel { font-size: 1.4em; line-height: 1.25; font-weight: 800; margin: 0 0 4px; }
.quelle { color: var(--leise); font-size: 0.8em; margin: 0 0 8px; }
.hinweis { color: var(--leise); font-size: 0.7em; margin: 0 0 20px; }
h2 { font-size: 1.25em; line-height: 1.3; font-weight: 800; margin: 1.4em 0 0.4em; }
h3, h4, h5, h6 { font-size: 1.05em; line-height: 1.35; font-weight: 800; margin: 1.2em 0 0.3em; }
p, li, figcaption, blockquote, pre { margin: 0 0 0.9em; }
ul, ol { padding-left: 1.3em; margin: 0 0 0.9em; }
blockquote { border-left: 3px solid var(--link); padding-left: 12px; color: var(--leise); }
pre, code { font-family: monospace; font-size: 0.85em; }
pre { white-space: pre-wrap; background: var(--mark); padding: 10px; border-radius: 6px; }
img { max-width: 100%; height: auto; border-radius: 6px; display: block; margin: 0.6em 0; }
figure { margin: 0 0 1em; }
figcaption { color: var(--leise); font-size: 0.8em; }
table { border-collapse: collapse; font-size: 0.85em; display: block; overflow-x: auto; }
th, td { border: 1px solid var(--linie); padding: 4px 8px; }
hr { border: 0; border-top: 1px solid var(--linie); margin: 1.5em 0; }
a { color: var(--link); }
.markiert { background: var(--mark); box-shadow: -8px 0 0 var(--mark); border-radius: 2px; }
</style></head>
<body>
<h1 class="titel">${e(titel)}</h1>
<p class="quelle">${e(seite)}</p>
<p class="hinweis">Lange drücken markiert einen Absatz für deine Notiz.</p>
<main id="artikel">$inhalt</main>
<script>
(function () {
  var BLOECKE = 'p, li, h2, h3, h4, h5, h6, blockquote, pre, figcaption, td, dd';
  function norm(t) { return (t || '').replace(/\s+/g, ' ').trim(); }
  window.einstellen = function (dunkel, groesse) {
    document.documentElement.classList.toggle('dunkel', !!dunkel);
    document.documentElement.style.setProperty('--groesse', groesse + 'px');
  };
  window.markieren = function (zitate) {
    var menge = {};
    (zitate || []).forEach(function (z) { menge[norm(z)] = true; });
    document.querySelectorAll('#artikel ' + BLOECKE.split(', ').join(', #artikel ')).forEach(function (el) {
      el.classList.toggle('markiert', !!menge[norm(el.textContent)]);
    });
  };
  var timer = null, x = 0, y = 0;
  document.addEventListener('touchstart', function (ev) {
    var el = ev.target.closest && ev.target.closest(BLOECKE);
    if (!el || !document.getElementById('artikel').contains(el)) return;
    x = ev.touches[0].clientX; y = ev.touches[0].clientY;
    timer = setTimeout(function () { timer = null; Leseliste.absatz(norm(el.textContent)); }, 550);
  }, { passive: true });
  function abbrechen() { if (timer) { clearTimeout(timer); timer = null; } }
  document.addEventListener('touchmove', function (ev) {
    var t = ev.touches[0];
    if (Math.abs(t.clientX - x) > 10 || Math.abs(t.clientY - y) > 10) abbrechen();
  }, { passive: true });
  document.addEventListener('touchend', abbrechen);
  document.addEventListener('touchcancel', abbrechen);
  document.addEventListener('contextmenu', function (ev) { ev.preventDefault(); });
  window.einstellen(${dunkel}, $groesse);
})();
</script>
</body></html>"""
    }

    /** JavaScript-Aufruf, der die Markierungen setzt. */
    fun markierenAufruf(zitate: List<String>): String =
        "window.markieren(" + LeseLogik.json.encodeToString(zitate) + ");"

    fun einstellenAufruf(dunkel: Boolean, groesse: Int): String = "window.einstellen($dunkel, $groesse);"
}
