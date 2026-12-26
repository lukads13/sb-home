# SB Home im Browser

Web-App für ganz SB Home im Konzept Heft (`docs/DESIGN.md`). Sie zeigt dieselben Daten wie die Handys,
direkt aus PocketBase am Heimserver, mit denselben Konten und Regeln. Kein eigener Dienst, kein Build-Schritt.

- Adresse: https://heimserver.tail424033.ts.net/home/ (nur über Tailscale), kurz `heimserver/home`
- Stand 26.12.2026: gemergt, am Pi noch nicht eingerichtet. Es fehlen „Einmalig am Pi“ (unten) und der Google-Zugang.
- Plan: https://claude.ai/artifact/2NHXqnTDv2vxzhJPGicPe5, Mockup: https://claude.ai/artifact/MvLMyBJ3WfdmLcSC6cc3hD

## Aufbau

| Datei | Wofür |
| --- | --- |
| `index.html`, `style.css`, `schrift/` | Seite, Farben und Schriften (Gabarito, Figtree) |
| `js/app.js` | Rahmen: Anmelden, Heft, Laschen, Hinweise |
| `js/seiten/` | je Ansicht eine Datei |
| `js/teile.js` | Symbole, Sticker, Zeilen, Köpfe |
| `js/logik/` | Reine Logik ohne Browser, entspricht den `…Logik.kt` der App |
| `js/daten.js` | Stand aller Module, Änderungen, Live-Meldungen, offline |
| `js/heimserver.js`, `js/kiste.js` | Zugriff auf PocketBase, letzter Stand im Browser |
| `js/aussehen.js`, `js/weg.js` | Theme und Umschlag je Person, Adressen der Ansichten |
| `js/kalender.js` | Termine aus Google über den Heimserver, monatsweise geladen (Einrichtung: `server/pocketbase/README.md`) |
| `js/pinnwand.js`, `js/logik/suche.js` | Anheften und Sammlungen (dieselben Verweise wie in der App), Suche über alle Module |
| `js/schreiber.js` | Titel und Text offener Notizen: speichern, Entwürfe, andere Fassungen |
| `editor/` | Editor der Notizen, gebaut aus `web/notiz-editor` (dort `npm run bauen`), derselbe wie in der App |
| `sw.js` | Vorrat, damit sich die Seite auch ohne Heimserver öffnet |
| `js/fremd/` | Preact 11.3.0 und htm 3.1.1 (MIT), unverändert bis auf Dateinamen und den Import in `hooks.js` |

Kommt eine Datei dazu, gehört sie auch in die Liste in `sw.js`. Ein Test prüft das.

## Regeln, die App und Web-App gemeinsam haben

An der Pinnwand hängen nur Verweise: `modul` heißt wie in der App (die Bibliothek also `leseliste`), Termine
stehen als `s:` und die Kennung bei Google, bei Serien die der Serie. Termine mit `l:` gibt es nur am Handy.

Wiederholungen rechnen beide selbst. Die Fälle in
`android/feature/todo/src/test/resources/faelle/wiederholung.json` prüfen beide Seiten. Ändert sich eine
Regel, zuerst dort den Fall ändern, dann Kotlin und JavaScript.

## Prüfen

- `npm test`: Logik und Daten, ohne Browser. Läuft auch in der CI.
- `POCKETBASE=/pfad/pocketbase node test/durchlauf.mjs [Bilderordner]`: klickt alles im Browser durch, mit
  einer leeren PocketBase und den Dateien aus `server/pocketbase`. Braucht Playwright.
- `node test/server.mjs 8080 http://127.0.0.1:8090`: zum Ausprobieren am PC.

## Einmalig am Pi

1. Ordner anlegen: `mkdir -p /srv/apps/web-home`. Läuft Caddy im Container, den Ordner in `compose.yaml` beim
   Dienst `caddy` lesend einhängen: `./web-home:/srv/web-home:ro`.
2. Im `Caddyfile` beim Block `heimserver.tail424033.ts.net` ergänzen (ohne Container ist der Pfad bei `root`
   `/srv/apps/web-home`):

   ```
   redir /home /home/
   handle_path /home/* {
   	root * /srv/web-home
   	header Cache-Control no-cache
   	header X-Content-Type-Options nosniff
   	header X-Frame-Options SAMEORIGIN
   	file_server
   }
   handle /api/* {
   	reverse_proxy 127.0.0.1:8090
   }
   ```

   Was der Block bisher tut (die Startseite), kommt in ein eigenes `handle { … }`. Die Verwaltung von
   PocketBase (`/_/`) bleibt auf Port 8004.
3. Für die kurze Adresse einen eigenen Block. Das Zertifikat gilt nur für den langen Namen, darum leitet er um:

   ```
   http://heimserver {
   	redir https://heimserver.tail424033.ts.net{uri}
   }
   ```

4. `caddy validate`, dann neu laden, dann ausrollen.

## Ausrollen

Am PC im Repo-Ordner `.\web\home\ausrollen.ps1` starten. Im Browser reicht danach Neu laden. Die Web-App
braucht kein Release und keine neue APK.

## Die alte Seite der Bibliothek

Diese Web-App ersetzt `web/bibliothek` (Port 8004, `/bibliothek/`). Sobald sie am Pi läuft: den Ordner
`pocketbase-public/bibliothek` durch eine Weiterleitung auf `/home/#/bib` ersetzen und `web/bibliothek` im Repo löschen.

## Grenzen

- Serien und Einladungen mit Gästen zeigt der Kalender nur an. Geändert werden sie in Google Kalender, wie bei der App.
- Artikel und Videos öffnen im Original. Leseansicht, Markieren, Player und Lesefortschritt gibt es nur am Handy.
- Erinnerungen lassen sich hier setzen, die Benachrichtigung kommt am Handy.
- Text, der beim Verbindungsabbruch gerade getippt wird, bleibt als Entwurf im Browser und wird danach gespeichert.
- Ohne Heimserver nur ansehen. Eintragen geht wieder mit Verbindung (von Lukas am 25.12.2026 so entschieden).
