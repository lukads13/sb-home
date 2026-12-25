# Editor des Moduls Notizen

Text-Editor auf Basis von [Tiptap](https://github.com/ueberdosis/tiptap) (MIT). Er läuft in einer WebView
in der App, ohne Netz. Gespeichert wird Markdown.

```
npm ci
npm run bauen   # schreibt android/feature/notizen/src/main/assets/notiz-editor.html
                # und web/home/editor/ für SB Home im Browser
npm test        # prüft die gebaute Datei in Chromium, braucht Playwright (sonst übersprungen)
```

Die gebaute Datei liegt im Repo, damit Gradle und CI kein Node brauchen. Nach jeder Änderung hier neu bauen
und mit einchecken. Lizenzen: `docs/lizenzen/Notiz-Editor.txt`.

Schnittstelle: Die App stellt `window.NotizApp` bereit (`geaendert(titel, text)`, `linkOeffnen(url)`, `bereit()`)
und ruft `window.notiz.laden(titel, text, neu)`, `window.notiz.farben(werte, dunkel)` und `window.notiz.jetzt()` auf.
