# Bibliothek am PC

> **Wird abgelöst.** Die Web-App für ganz SB Home (`web/home`) ersetzt diese Seite, sobald sie am Pi läuft.
> Bis dahin ist diese hier in Betrieb. Neues kommt nur noch in `web/home` dazu.

Kleine Web-App für die Bibliothek (Lesen und Videos) aus SB Home. Sie zeigt dieselben Daten wie
das Handy, direkt aus PocketBase am Heimserver, ohne eigenen Server und ohne Build-Schritt.

Adresse: https://heimserver.tail424033.ts.net:8004/bibliothek/ (nur über Tailscale)

## Aufbau

| Datei | Wofür |
| --- | --- |
| `index.html`, `style.css` | Seite und Aussehen (Farben und Schrift aus Entwurf D) |
| `app.js` | Anmelden, Liste, Eintrag, Notizen |
| `logik.js` | Reine Logik, entspricht `LeseLogik.kt` und `VideoLogik.kt` der App |
| `heimserver.js` | Zugriff auf PocketBase (Anmeldung, Lesen, Ändern) |
| `test/` | Tests der Logik: `node --test test/*.test.mjs` |
| `ausrollen.ps1` | Kopiert die Dateien auf den Pi |

PocketBase liefert die Seite selbst aus (Ordner `pb_public`), darum gibt es keine CORS-Fragen und
die Anmeldung ist dieselbe wie am Handy (Sammlung `users`). Die Regeln von `lese_eintraege` und
`lese_notizen` lassen jede Person nur ihre eigenen Einträge sehen.

## Einmalig am Pi

1. In `compose.yaml` beim Dienst `pocketbase` ein Volume `./pocketbase-public:/pb_public:ro` und
   beim Startbefehl `--publicDir=/pb_public` ergänzen, dann `docker compose up -d pocketbase`.
2. In der Sammlung `users` die Regel „create“ auf „nur Verwaltung“ stellen, damit sich niemand
   selbst ein Konto anlegen kann.

## Ausrollen

Am PC im Repo-Ordner `.\web\bibliothek\ausrollen.ps1` starten. Ein Neustart ist nicht nötig, im
Browser reicht Neu laden.

## Grenzen

- Kein Offline-Betrieb: Ist der Heimserver nicht erreichbar, zeigt die Seite einen Hinweis.
- Lesen und Videos öffnen im Original (neuer Tab). Leseansicht, Markieren und Player gibt es nur am Handy.
- Die Erinnerung für die Wiedervorlage kommt am Handy.
