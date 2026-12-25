package at.lukas.sbhome.leseliste

import kotlinx.serialization.Serializable

/** Farben des Artikels als CSS-Werte (#RRGGBB). Die Namen sind zugleich die der CSS-Variablen. */
@Serializable
data class LeseFarben(val hinter: String, val schrift: String, val leise: String, val linie: String, val mark: String, val link: String)

/**
 * Baut die Seite für die WebView der Leseansicht: Titel, Quelle und der gespeicherte Artikel,
 * dazu Schrift, hell/dunkel und ein kleines Skript fürs Markieren.
 *
 * Markieren: Langes Drücken wählt den ganzen Absatz aus, die Android-Griffe passen die Auswahl an
 * (einzelne Sätze oder über Absätze hinweg), „Markieren“ im Auswahlmenü holt den Text über
 * `auswahlText()`. Ein Tipp auf Markiertes ruft `Leseliste.markierung(zitat)` auf.
 * `einstellen(farben, groesse)` und `markieren([zitate])` ändern die Seite ohne Neuladen.
 */
object LeseSeite {
    /** So viel Platz (dp) lässt die Seite oben und unten für Kopf und Leiste, die über ihr liegen. */
    const val OBEN = 88
    const val UNTEN = 280

    fun html(titel: String, seite: String, inhalt: String, farben: LeseFarben, groesse: Int, start: Float = 0f): String {
        val e = ArtikelAufbereitung::escape
        return """<!DOCTYPE html>
<html lang="de"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<style>
@font-face { font-family: Figtree; src: url('file:///android_res/font/figtree.ttf'); font-weight: 300 900; }
@font-face { font-family: Gabarito; src: url('file:///android_res/font/gabarito.ttf'); font-weight: 400 900; }
:root { --groesse: ${groesse}px; ${farben.css()} }
html, body { margin: 0; background: var(--hinter); color: var(--schrift); }
body { font-family: Figtree, sans-serif; font-size: var(--groesse); line-height: 1.6; padding: ${OBEN}px 22px ${UNTEN}px;
  overflow-wrap: break-word; }
h1.titel, .quelle, .hinweis { -webkit-user-select: none; user-select: none; }
h1, h2, h3, h4, h5, h6 { font-family: Gabarito, sans-serif; font-weight: 600; }
h1.titel { font-size: 1.6em; line-height: 1.2; margin: 0 0 6px; }
.quelle { color: var(--leise); font-size: 0.8em; margin: 0 0 8px; }
.hinweis { color: var(--leise); font-size: 0.7em; margin: 0 0 20px; }
h2 { font-size: 1.25em; line-height: 1.3; margin: 1.4em 0 0.4em; }
h3, h4, h5, h6 { font-size: 1.05em; line-height: 1.35; margin: 1.2em 0 0.3em; }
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
mark.markiert { background: var(--mark); color: inherit; border-radius: 2px; }
::selection { background: rgba(185, 140, 242, 0.45); }
</style></head>
<body>
<h1 class="titel">${e(titel)}</h1>
<p class="quelle">${e(seite)}</p>
<p class="hinweis">Lange drücken wählt einen Absatz aus. Mit den Griffen anpassen, dann „Markieren“.</p>
<main id="artikel">$inhalt</main>
<script>
(function () {
  var BLOECKE = 'p, li, h2, h3, h4, h5, h6, blockquote, pre, figcaption, td, dd';
  var artikel = document.getElementById('artikel');
  function norm(t) { return (t || '').replace(/\s+/g, ' ').trim(); }
  window.einstellen = function (farben, groesse) {
    Object.keys(farben).forEach(function (f) { document.documentElement.style.setProperty('--' + f, farben[f]); });
    document.documentElement.style.setProperty('--groesse', groesse + 'px');
  };

  // ---- Markierungen zeichnen: Zitate im Text suchen und mit <mark> umschließen ----
  function entmarken() {
    artikel.querySelectorAll('mark.markiert').forEach(function (m) {
      var p = m.parentNode;
      while (m.firstChild) p.insertBefore(m.firstChild, m);
      p.removeChild(m);
      p.normalize();
    });
  }
  function blockVon(n) {
    var e = n.parentElement;
    while (e && e !== artikel) {
      if (getComputedStyle(e).display !== 'inline') return e;
      e = e.parentElement;
    }
    return artikel;
  }
  // Text des Artikels mit zusammengefassten Leerzeichen; map[i] = [Textknoten, Stelle] oder null
  function index() {
    var w = document.createTreeWalker(artikel, NodeFilter.SHOW_TEXT, null);
    var text = '', map = [], n, nr = -1, letzter = null, leer = true;
    while ((n = w.nextNode())) {
      nr++;
      var b = blockVon(n);
      if (b !== letzter && !leer) { text += ' '; map.push(null); leer = true; }
      letzter = b;
      var d = n.data;
      for (var i = 0; i < d.length; i++) {
        if (/\s/.test(d[i])) {
          if (leer) continue;
          text += ' '; map.push([n, i, nr]); leer = true;
        } else {
          text += d[i]; map.push([n, i, nr]); leer = false;
        }
      }
    }
    return { text: text, map: map };
  }
  window.markieren = function (zitate) {
    entmarken();
    var ix = index(), teile = [], belegt = [];
    (zitate || []).forEach(function (z) {
      var q = norm(z);
      if (!q) return;
      var von = ix.text.indexOf(q);
      if (von < 0) return;
      var bis = von + q.length;
      if (belegt.some(function (r) { return von < r[1] && bis > r[0]; })) return;
      belegt.push([von, bis]);
      var akt = null;
      for (var k = von; k < bis; k++) {
        var m = ix.map[k];
        if (!m) continue;
        if (akt && akt.knoten === m[0]) { akt.ende = m[1] + 1; }
        else { akt = { knoten: m[0], nr: m[2], start: m[1], ende: m[1] + 1, zitat: z }; teile.push(akt); }
      }
    });
    // Hinten anfangen, damit frühere Stellen im selben Knoten gültig bleiben
    teile.sort(function (a, b) { return (b.nr - a.nr) || (b.start - a.start); });
    teile.forEach(function (t) {
      var n = t.knoten;
      if (t.ende < n.length) n.splitText(t.ende);
      var stueck = t.start > 0 ? n.splitText(t.start) : n;
      var m = document.createElement('mark');
      m.className = 'markiert';
      m.setAttribute('data-zitat', t.zitat);
      stueck.parentNode.insertBefore(m, stueck);
      m.appendChild(stueck);
    });
  };

  // ---- Auswahl: langes Drücken wählt den ganzen Absatz, die Griffe passen an ----
  var timer = null, x = 0, y = 0, langBlock = null, langZeit = 0;
  document.addEventListener('touchstart', function (ev) {
    var el = ev.target.closest && ev.target.closest(BLOECKE);
    if (!el || !artikel.contains(el)) return;
    x = ev.touches[0].clientX; y = ev.touches[0].clientY;
    timer = setTimeout(function () { timer = null; langBlock = el; langZeit = Date.now(); }, 350);
  }, { passive: true });
  function abbrechen() { if (timer) { clearTimeout(timer); timer = null; } }
  document.addEventListener('touchmove', function (ev) {
    var t = ev.touches[0];
    if (Math.abs(t.clientX - x) > 10 || Math.abs(t.clientY - y) > 10) abbrechen();
  }, { passive: true });
  document.addEventListener('touchend', abbrechen);
  document.addEventListener('touchcancel', abbrechen);
  document.addEventListener('selectionchange', function () {
    if (!langBlock) return;
    var b = langBlock;
    langBlock = null;
    if (Date.now() - langZeit > 1500) return;
    var sel = window.getSelection();
    if (!sel.rangeCount || sel.isCollapsed) return;
    var r = document.createRange();
    r.selectNodeContents(b);
    sel.removeAllRanges();
    sel.addRange(r);
  });
  window.auswahlText = function () {
    var sel = window.getSelection();
    var t = sel ? norm(sel.toString()) : '';
    if (sel) sel.removeAllRanges();
    return t;
  };
  artikel.addEventListener('click', function (ev) {
    var m = ev.target.closest && ev.target.closest('mark.markiert');
    var sel = window.getSelection();
    if (m && (!sel || sel.isCollapsed)) Leseliste.markierung(m.getAttribute('data-zitat'));
  });
  // ---- Lesefortschritt: beim Rollen an die Anzeige, höchstens einmal pro Sekunde zum Merken ----
  // Beim Weiterlesen verschwindet die Bedienung, beim Zurückrollen und am Ende kommt sie wieder.
  var zuletzt = 0, leiste = true, gemeldet = 0, wartet = null;
  function anteil() {
    var max = document.documentElement.scrollHeight - window.innerHeight;
    return max <= 0 ? 1 : Math.min(1, Math.max(0, window.scrollY / max));
  }
  function melden() { wartet = null; gemeldet = Date.now(); Leseliste.fortschritt(anteil()); }
  window.addEventListener('scroll', function () {
    var y = window.scrollY, a = anteil();
    if (a >= 0.98 || y < 24) { leiste = true; zuletzt = y; }
    else if (Math.abs(y - zuletzt) > 16) { leiste = y < zuletzt; zuletzt = y; }
    Leseliste.stelle(a, leiste);
    if (wartet) return;
    wartet = setTimeout(melden, Math.max(0, 1000 - (Date.now() - gemeldet)));
  }, { passive: true });
  window.springen = function (a) {
    var max = document.documentElement.scrollHeight - window.innerHeight;
    if (a > 0 && a < 0.98 && max > 0) window.scrollTo(0, a * max);
    zuletzt = window.scrollY;
    Leseliste.stelle(anteil(), true);
  };
  window.addEventListener('load', function () { window.springen($start); });
})();
</script>
</body></html>"""
    }

    /** JavaScript-Aufruf, der die Markierungen setzt. */
    fun markierenAufruf(zitate: List<String>): String =
        "window.markieren(" + LeseLogik.json.encodeToString(zitate) + ");"

    fun einstellenAufruf(farben: LeseFarben, groesse: Int): String = "window.einstellen(${LeseLogik.json.encodeToString(farben)}, $groesse);"

    private fun LeseFarben.css() = "--hinter: $hinter; --schrift: $schrift; --leise: $leise; --linie: $linie; --mark: $mark; --link: $link;"

    const val AUSWAHL_AUFRUF = "window.auswahlText();"
}
