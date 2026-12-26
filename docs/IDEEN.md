# Ideen und Push-Backlog

Stand: 26.12.2026. Hier steht nur, was offen ist, dazu eine kurze Liste des Umgesetzten.
Fertige Pakete, alte Pläne und Überholtes stehen in [`ARCHIV.md`](ARCHIV.md).

## Als Nächstes
Alles hier ist gemergt oder entschieden, aber noch nicht im Alltag angekommen. Die Reihenfolge zählt.

1. **Pi-Schritt Pinnwand:** die Migrationen `1798200000_pinnwand.js` und `1798210000_sammlungen.js` und den Hook
   `pinnwand.pb.js` am Pi einspielen. Muss vor dem nächsten Release sein, sonst stockt der Abgleich aller Module.
2. **Release:** bringt das Konzept Heft (PR 59 bis 65) und zwei Korrekturen für Notizen (PR 57, 71) auf die Handys.
   Letzte veröffentlichte Version ist v0.1.13 vom 23.12.2026.
3. **Web-App am Pi ausrollen:** Adresse in Caddy und Google-Zugang einrichten, siehe
   [`web/home/README.md`](../web/home/README.md) und [`server/pocketbase/README.md`](../server/pocketbase/README.md).
   Den Editor in `web/home/editor/` vorher neu bauen, weil PR 71 später kam.
4. **Alte Bibliothek-Seite ablösen:** `/bibliothek/` auf die Web-App umleiten und `web/bibliothek` löschen, sobald die Web-App läuft.
5. **Öfter holen:** Die App holt bei jedem Öffnen und im Hintergrund stündlich, bisher alle sechs Stunden
   (entschieden am 25.12.2026). Vorher den Akkuverbrauch messen. Betrifft core.

## Offene Ideen

### Über alle Module
- **Teilen aus jeder App** (25.12.): ein gemeinsames Ziel „SB Home“ statt je eines für Bibliothek und Notizen. Link, Text oder Bild hineinteilen, die App schlägt das passende Modul vor.
- **Themenmappe** (25.12.): „Silvester“ sammelt Termin, Einkauf, Rezept und Fotos auf einer Seite. Die Sammlung an der Pinnwand (gespeicherte Suche) ist eine erste Form. Vorschlag: sie um „Eintrag dazulegen“ erweitern, damit auch hineinkommt, was das Suchwort nicht enthält. Urteil offen.
- **Labels in allen Modulen:** nach core heben. Die Sammlung `labels` am Pi ist dafür schon allgemein, bisher nutzen sie nur die Notizen.
- **Offline-Streifen:** In To-do, Bibliothek und auf Heute verschwand er bei jedem Verbindungsversuch kurz, dabei sprang die Seite. In den Notizen behoben (PR 57). Seit dem Umbau auf Heft nicht neu geprüft. Empfehlung: einmal zentral in core lösen.
- **Kühlschrank-Modus** (25.12.): Ein altes Tablet in der Küche zeigt dauerhaft den gemeinsamen Tag und die Einkaufsliste. Offen: Welches Profil läuft dort, und was ist ohne Entsperren zu sehen? Privates darf nicht erscheinen.
- **Wochenrückblick** (25.12.): am Sonntag eine ruhige Seite mit Erledigtem, Fotos und dem, was nächste Woche ansteht.
- **KI-Dienst** (20.12.): Tagesbriefing und Termin aus einem Satz im Kalender, später auch für die Bibliothek. Nur geplant, auf Wunsch von Lukas nicht umsetzen, bis er es sagt. Offen: Anbieter in der EU oder eigenes Modell auf stärkerer Hardware. [Plan](https://claude.ai/artifact/TFtQB98D85kP4G5Wqgzx8p)

### To-do
- **Einkaufsmodus** (25.12.): eine Liste mit großer Schrift, der Bildschirm bleibt an, und beide sehen sofort, was schon im Wagen liegt. Braucht häufigeres Holen oder eine offene Verbindung zum Pi, nur solange der Modus an ist (Akku).
- **Microsoft To Do:** Die Anbindung (PR 7) liegt ausgeblendet im Paket `todo.microsoft`. Eher nicht gebraucht, auf Wunsch von Lukas aber offen gehalten.

### Notizen
- **Paket B, Verknüpfen:** aus einer Notizzeile ein verknüpftes To-do machen, Notiz aus einem To-do oder Bibliothekseintrag anlegen (mit Quelle), reine Links in die Bibliothek verschieben. Braucht kleine Verträge in core.
- **Paket C, „Für Claude“:** Das Label gibt Notizen und To-dos zum Lesen frei.
- **Eigene Sprachaufnahme:** sehr niedrige Priorität, das Mikrofon der Tastatur reicht.

### Bibliothek
- **Gespeichertes auswerten** (14. und 18.12.): Chromes Leseliste, gespeicherte Tab-Gruppen, Reddit und Instagram auslesen und bewerten wie beim Aufräumen der Lesezeichen (lesen, Video, Lesezeichen, löschen), Gutes übernehmen. In Chrome über Chrome selbst ändern, sonst holt die Synchronisierung alles zurück.
- **Habit-Tracker für Bücher** (25.12.): zählt gelesene Bücher und vergleicht mit der Vorperiode (Monat, Quartal, Jahr). Vorbereitet: Der Tag des Lesens wird seit PR 61 gemerkt, aber nur am Handy. Es fehlen ein Feld am Pi und die Art „Buch“. Offen: dritter Bereich der Bibliothek oder eigenes Modul, und ob weitere Gewohnheiten dazukommen.
- **Audio und Hörbücher** (20.12.) als weiterer Bereich.

### Neue Module
- **Fotos:** die eigenständige App [`fotoapp`](https://github.com/lukads13/fotoapp) als Modul übernehmen. Bis dahin zeigt die Lasche nur einen Hinweis.
- **Rezepte** (20.12.): die Rezepte-App „Umami“ einbinden, die schon benutzt wird.
- **Tanken und Kilometerstände.**
- **Chat im Browser** (12.12.): auch ohne Tailscale erreichbar, mit eigener Anmeldung davor. Entscheidung offen, Mockup auf der [Ideen-Fläche](https://claude.ai/artifact/QpunCYy4BpjUgTEgpmwfPo).

### Kleine Aufräumarbeiten
- Die Schrift `atkinson_next.ttf` in `core/ui` benutzt seit dem Umbau auf Heft kein Code mehr, sie könnte weg.

## Umgesetzt

| Idee | PR | Stand |
|---|---|---|
| Offline-Zustand, wenn der Heimserver nicht erreichbar ist | 10, 13, 50 | am Handy |
| Profil fest pro Handy, Module je Profil | 8, 9 | am Handy |
| Eine gemeinsame Anmeldung am Heimserver | 43, 46, 48 | am Handy |
| Abhaken direkt auf Heute | 44, 48 | am Handy |
| To-dos im Kalender | 45, 47, 48 | am Handy |
| Eigene To-do mit geteilten Listen, Wiederholen, Mein Tag, Erinnern, Suche | 12, 15, 26, 39, 40 | am Handy |
| Kalender: ansehen, eintragen, Woche, Wischen | 20 bis 25, 42 | am Handy |
| Bibliothek: Suche, Mehrfachauswahl, Kategorien, Markieren, Lesefortschritt | 28 bis 35 | am Handy |
| Bibliothek: Videos mit Player und Zeitmarken | 36 bis 38 | am Handy |
| Bibliothek am PC (erste Web-App) | 41 | läuft am Pi, wird abgelöst |
| Notizen mit Editor, Schnellnotiz, Teilen, Labels | 52 bis 55 | am Handy |
| Eigenes App-Logo | 49 | am Handy |
| Konzept Heft: Laschen, Heute als Tagesblatt, Themes | 59 bis 61, 64, 65 | gemergt, wartet auf Release |
| Pinnwand, Suche über alle Module, Sammlungen | 62, 63 | gemergt, wartet auf Pi-Schritt und Release |
| SB Home im Browser, auch Notizen am PC schreiben | 66 bis 70, 72, 73 | gemergt, wartet auf das Ausrollen am Pi |

„Am Handy“ heißt: in v0.1.13 oder früher veröffentlicht.

## Push-Backlog
Zurzeit ist kein neues Paket geschnürt. Wird eine offene Idee PR-reif (Ziel, Umfang, Entscheidungen, Tests), kommt sie hierher.
