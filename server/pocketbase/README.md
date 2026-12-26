# PocketBase am Heimserver: Dateien für SB Home

Migrationen und Hooks, die eine App-Funktion am Pi braucht. Sie werden nicht automatisch verteilt:
Nach dem OK des Besitzers kopiert eine Wartungssitzung sie in die Ordner `pb_migrations` und `pb_hooks`
der PocketBase am Pi und startet den Container neu. PocketBase führt neue Migrationen beim Start aus.

| Datei | Wofür |
| --- | --- |
| `pb_migrations/1797200000_todo.js` | Sammlungen `todo_listen` und `todo_aufgaben` mit Rechten (eigene und geteilte Listen) |
| `pb_migrations/1797300000_todo_mein_tag.js` | Sammlung `todo_mein_tag`: Mein Tag pro Person, auch in geteilten Listen |
| `pb_migrations/1797500000_todo_erinnerung.js` | Feld `erinnerung` an `todo_aufgaben` (Zeitpunkt für „Erinnern“) |
| `pb_migrations/1797600000_users_nur_verwaltung.js` | Konten legt nur die Verwaltung an (keine Selbst-Registrierung) |
| `pb_migrations/1798000000_notizen.js` | Sammlungen `labels` und `notizen` mit Rechten (privat oder geteilt; Teilen beenden und Löschen nur durch den Besitzer) |
| `pb_migrations/1798200000_pinnwand.js` | Sammlung `pinnwand`: gemeinsame Verweise auf angeheftete Einträge, ohne Inhalte |
| `pb_migrations/1798210000_sammlungen.js` | Sammlung `sammlungen`: gespeicherte Suchen an der Pinnwand, privat oder geteilt |
| `pb_migrations/1798300000_google_zugang.js` | Sammlung `google_zugang`: Zugang zum Google Kalender je Person, verschlüsselt und nur für die Hooks |
| `pb_hooks/google_kalender.pb.js`, `pb_hooks/google_kalender.js` | Anmeldung bei Google, Lesen und Schreiben der Termine für die Web-App (`/api/kalender/…`) |
| `pb_hooks/pinnwand.pb.js` | Besitzer einer offline angelegten Sammlung setzen |
| `pb_hooks/notizen.pb.js` | Besitzer setzen, bei gleichzeitiger Änderung die ältere Fassung als „… (andere Fassung)“ aufheben, Papierkorb nach 30 Tagen leeren |
| `pb_hooks/todo.pb.js` | Besitzer einer offline angelegten Liste bzw. eines Mein-Tag-Eintrags setzen, nächtliches Aufräumen erledigter Aufgaben und alter Mein-Tag-Einträge |

Stand am Pi, 26.12.2026: Eingespielt ist alles bis `1798000000_notizen.js` mit den Hooks `todo.pb.js` und `notizen.pb.js`.
**Es fehlen** Pinnwand und Sammlungen (vor dem nächsten Release nötig) und der Google-Zugang (für den Kalender der Web-App).

Nicht hier im Repo, nur am Pi unter `/srv/apps`: die Sammlungen `lese_eintraege` und `lese_notizen` der Bibliothek, ihre Migration
`1797400000_bibliothek_status.js` und der Hook `lese_vorschau` für Titel und Vorschaubild.

Prüfen nach dem Einspielen: mit beiden Profilen anmelden; eine eigene Liste von Lukas darf Juliane nicht sehen,
eine geteilte schon. Einträge in `todo_mein_tag` sieht nur, wer sie angelegt hat.

Die Migrationen `1798000000_notizen.js`, `1798200000_pinnwand.js` und `1798210000_sammlungen.js` müssen am Pi sein,
bevor eine App mit Notizen bzw. Pinnwand auf ein Handy kommt:
Fehlt eine Sammlung, bricht der gemeinsame Abgleich ab, und zwar für alle Module.

## Google Kalender

Nur für die Web-App, die App am Handy braucht davon nichts. Einmal am Pi:

1. Migration und beide Hook-Dateien einspielen.
2. Einen Schlüssel mit genau 32 Zeichen erzeugen, z. B. `openssl rand -hex 16`, und als `SBHOME_SCHLUESSEL` in
   `/srv/apps/.env` eintragen. In `compose.yaml` beim Dienst `pocketbase` unter `environment` durchreichen:
   `SBHOME_SCHLUESSEL: ${SBHOME_SCHLUESSEL}`. Er gehört nie ins Repo. Geht er verloren, müssen sich beide neu verbinden.
3. Container neu starten. Der Pi muss `oauth2.googleapis.com` und `www.googleapis.com` erreichen.

Danach verbindet sich jede Person selbst auf der Seite Kalender der Web-App; die Schritte bei Google stehen dort.
Bei Google gilt der [persönliche Modus](https://support.google.com/cloud/answer/15549945): ein Projekt je Person, keine
Prüfung durch Google, keine Abmeldung nach sieben Tagen. Der Heimserver bekommt zwei Rechte: die Liste der Kalender
lesen, Termine lesen und schreiben.
