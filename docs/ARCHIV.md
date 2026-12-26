# Archiv

Fertige Pakete, alte Pläne und Überholtes, zum Nachlesen. Hier wird nichts mehr geplant. Was offen ist, steht in [`IDEEN.md`](IDEEN.md).
Archiviert am 26.12.2026. Die Pakettexte sind im Wortlaut geblieben, auch wo sie inzwischen überholt sind.

## Überholte Entscheidungen

| Früher | Heute | Seit |
|---|---|---|
| Aussehen nach Entwurf D: dunkelblauer Kopf, Leiste unten, „Mehr“, Schrift Atkinson Hyperlegible Next | Konzept Heft mit Laschen, Schriften Gabarito und Figtree, siehe [`DESIGN.md`](DESIGN.md) | 25.12.2026 |
| To-do über Microsoft To Do | eigene To-do am Heimserver, die Microsoft-Anbindung ist ausgeblendet | 13.12.2026 |
| Leseliste | heißt Bibliothek und enthält auch Videos, die Modul-Id bleibt `leseliste` | 18.12.2026 |
| Eigene Anmeldung je Modul | eine Anmeldung in der Hülle | 20.12.2026 |
| Release bei jedem Merge | Release nur auf „release“, dazu Freigabe auf GitHub | 13. und 23.12.2026 |
| Suchtreffer als Notiz sammeln | Sammlung an der Pinnwand, die sich selbst ergänzt | 25.12.2026 |
| Web-App nur für die Bibliothek | Web-App für ganz SB Home in `web/home` | 25.12.2026 |
| Kalender am PC nur lesen, über eine geheime iCal-Adresse | Anmeldung bei Google am Heimserver, lesen und schreiben | 25.12.2026 |
| Musik als Modul | vorerst nicht, Musik läuft über Navidrome am Pi | 12.12.2026 |
| Bibliothek: Vorschaubilder und „Als To-do“ aus einer Notiz | gestrichen | 18.12.2026 |

## Pläne und Mockups zu fertigen Themen

| Dokument | Thema |
|---|---|
| [Umbau auf Module](https://claude.ai/artifact/2jm5bSgs7MZihoDtWnRMnv) | Aufbau in Hülle, core und Features, gilt weiter |
| [Super-App UI-Entwürfe](https://claude.ai/artifact/Q3ZTTAwN4scbHBPVMkUh8t) | Entwürfe A bis D und Kalender, von Heft abgelöst |
| [Acht Design-Konzepte](https://claude.ai/artifact/LvHymD7VsgDJaY8fRKqMiv) | Prototyp, gewählt ist „Heft“ |
| [Logo-Varianten](https://claude.ai/artifact/Ffcp29QPeM1HNMPAnqbfDh) | gewählt ist Variante 3 mit Lila |
| [Profile und Module je Profil](https://claude.ai/artifact/Th8DrqHeRUzXVoJjYEx5Ff) | Paket Hülle 1 |
| [Offline-Abgleich in core](https://claude.ai/artifact/4UxWnrxz2ER8Pt8JAMHMiB) | Paket Hülle 2 |
| [Anmeldung, Abhaken auf Heute, To-dos im Kalender](https://claude.ai/artifact/CdFFWVLVVxExoXuetKZqST) | Paket Hülle 3 |
| [Plan Leseliste](https://claude.ai/artifact/HjrMeMaDpb732kJNBJrirw), [nächstes Paket](https://claude.ai/artifact/UNSBxdCHnfaZ7mK5YTVBZP), [Mock-up](https://claude.ai/artifact/Vr5vRbJqCRa17bAWirpp6k) | Bibliothek, Bereich Lesen |
| [Watchlist für Videos](https://claude.ai/artifact/VqyhtcYDunrVg9RfSbKVo7) | Bibliothek, Bereich Videos |
| [Bibliothek am PC](https://claude.ai/artifact/DGqGSh9x5aydZNKBiejYRf) | erste Web-App, wird von `web/home` abgelöst |
| [Plan To-do](https://claude.ai/artifact/DMaLRukv1vVYoz8w2dLMfj), [Mockup](https://claude.ai/artifact/Gtc5cMoCf2bmpmqsKii2Z5) | Paket 3 |
| [Plan Notizen](https://claude.ai/artifact/R6GqGf6nVLwE1zh9YroDFB) | Paket 5, Pakete B und C sind noch offen |
| [Plan Web-App](https://claude.ai/artifact/2NHXqnTDv2vxzhJPGicPe5), [Mockup](https://claude.ai/artifact/MvLMyBJ3WfdmLcSC6cc3hD) | Paket 7 |

## Fertige Pakete

### Pakete ohne eigenen Plantext

| Paket | PR | Veröffentlicht |
|---|---|---|
| Umbau auf Module | 4 bis 6 | v0.1.4 |
| Bibliothek, zweites Paket (Suche, Auswahl, Kategorien, Leseansicht, Markieren, Fortschritt) | 28 bis 35 | v0.1.7 |
| Bibliothek, Videos | 36 bis 38 | v0.1.8 |
| Hülle 3: gemeinsame Anmeldung, Abhaken auf Heute, To-dos im Kalender | 43 bis 48 | v0.1.10 |
| Paket 6: Konzept Heft | 59 bis 65 | noch nicht |

### Wo die Pakete unten gelandet sind

| Paket | PR | Veröffentlicht |
|---|---|---|
| 1 Grundgerüst und Kalender | 1 | v0.1.1 |
| 2 Leseliste | 2, 3 | v0.1.2, v0.1.3 |
| 3 To-do am Heimserver | 12, 15, 26, 39, 40 | v0.1.4 bis v0.1.9 |
| 4 Kalender | 20 bis 25 | v0.1.6 |
| Hülle 1 Profile und Module je Profil | 8, 9 | v0.1.4 |
| Hülle 2 Offline-Abgleich | 10, 11 | v0.1.4 |
| 5 Notizen | 52 bis 55 | v0.1.13 |
| 7 SB Home im Browser | 66 bis 70, 72, 73 | braucht kein Release, noch nicht am Pi |

### Paket 1: Grundgerüst und Kalender
1. `feat/grundgeruest` – Projekt, CI (Prüfen + Release), Selbst-Update aus GitHub Releases (Knopf + jeder 10. Start), Design aus Entwurf D, Startseite „Heute“ mit Tageslinie und Terminen aus dem Kalender-Speicher von Android.

### Paket 2: Leseliste
Plan: https://claude.ai/artifact/HjrMeMaDpb732kJNBJrirw (von Lukas freigegeben am 12.12.2026).
Am Pi erledigt: PocketBase-Sammlungen `lese_eintraege` und `lese_notizen`, Hook für Titel und Vorschaubild, Konten je Profil, 540 Einträge importiert.
Anmeldung: Profil wählen und Passwort einmal eingeben, die App speichert es mit dem Android-Keystore verschlüsselt.
1. `feat/leseliste-liste` – gemergt (PR #2, v0.1.2): Modul unter Mehr, Anmeldung, Liste, Status per Menü.
2. `feat/leseliste-kategorie` – vier Reiter (Neu, Wiedervorlage, Weiterverwenden, Gelesen) mit Erklärung, Kategorie über Auswahlliste von unten.
3. `feat/leseliste-offline` – Speicher am Handy (eingebautes SQLite, wie in der Foto-App, statt Room), Abgleich mit dem Pi per WorkManager. Änderungen gehen auch ohne Pi; die App erzeugt die PocketBase-Ids selbst, damit neue Einträge offline entstehen können. Wartende Änderungen gewinnen beim Holen, bis sie gesendet sind.
4. `feat/leseliste-teilen` – „Teilen → Leseliste“ aus jeder App, Kategorie-Vorschlag nach Stichworten, Auswahl „Wann?“ (Neu, morgen, in 1 Woche). Titel und Vorschaubild holt danach der Hook am Pi.
5. `feat/leseliste-lesen` – Leseansicht hell und dunkel mit Schriftgröße (Readability4J), Original als Rückfall. Im WLAN holt der Abgleich bis zu 30 Artikel aus Neu und Wiedervorlage vorab, damit sie offline lesbar sind.
6. `feat/leseliste-notizen` – Absatz lange drücken markiert ihn als Zitat, eigene Gedanken, Notizen-Seite, teilen als Markdown.
7. `feat/leseliste-wiedervorlage` – Wiedervorlage morgen, in 1 Woche oder 1 Monat, Benachrichtigung täglich um 8 Uhr, Hinweis auf „Heute“.

Ideen für später: Markieren einzelner Sätze statt ganzer Absätze (seit 18.12. im nächsten Leseliste-Paket). Vorschaubilder und „Als To-do“ aus einer Notiz auf Wunsch gestrichen (18.12.).

### Paket 3: To-do am Heimserver
Eigene To-do am Pi statt Microsoft To Do (Entra geht vorerst nicht). Mockup:
https://claude.ai/artifact/Gtc5cMoCf2bmpmqsKii2Z5, Plan: https://claude.ai/artifact/DMaLRukv1vVYoz8w2dLMfj
(von Lukas am 13.12.2026 beantwortet). Offline über den Abgleich in core:daten. Gesendet werden nur
geänderte Felder, so gewinnt pro Feld die letzte Änderung am Pi. Sammlungen und Hook für den Pi liegen in
`server/pocketbase/`.
1. `feat/todo-listen` – Speicher am Handy, Abgleich, Übersicht „Meine Listen“ und „Geteilt“, Liste anlegen,
   umbenennen, teilen, löschen, Aufgaben anlegen, abhaken mit „Rückgängig“, löschen (lange drücken).
2. `feat/todo-detail` – Detailseite: Schritte, Beschreibung, Fällig, Wichtig, Zuständig.
3. `feat/todo-wiederholen` – Wiederholung „nach Plan“ oder „ab Erledigen“, erledigte Kopie beim Abhaken.
4. `feat/todo-mein-tag` – Mein Tag (pro Person, um Mitternacht leer), Vorschläge (überfällig, heute fällig,
   dir zugewiesen, von gestern übrig), Wichtig, Geplant, Karte auf „Heute“ (Sammlung `todo_mein_tag`).
5. `feat/todo-erinnerung` – eigenes Feld „Erinnern“: später heute, morgen, 1 Tag vorher, 1 Woche vorher,
   Datum und Uhrzeit. Benachrichtigung mit „Erledigt“. In geteilten Listen bei beiden, mit Zuständigem nur dort.
6. `feat/todo-suche` – Suche über alle Listen (Titel, Schritte, Beschreibung), Erledigte zuschaltbar.
7. `feat/todo-sortieren` – Sortieren je Liste (Erstelldatum, Alphabetisch, Zu Mein Tag hinzugefügt; dazu
   Fälligkeit als bisheriger Standard), am Handy gemerkt, und Aufgaben in eine andere Liste verschieben
   (lange drücken, „Zuständig“ fällt in eigenen Listen weg).

Antworten von Lukas (18.12.2026) und Mockup-Reihe 2 (Screens 6 bis 10) auf derselben Fläche.

Die Microsoft-Anbindung (PR 7) liegt ausgeblendet im Paket `todo.microsoft`. Eher nicht gebraucht, aber offen.

Wünsche an Hülle und core:
- Abhaken direkt auf „Heute“: `HeuteKarte` bräuchte Zeilen mit Aktion (z. B. `aktionen: List<KartenZeile>`).
- Eine gemeinsame Anmeldung am Heimserver: steht oben unter Ideen (Hülle).

### Paket 4: Kalender
Mockup: https://claude.ai/artifact/Q3ZTTAwN4scbHBPVMkUh8t, Seite „Kalender“ (K1 bis K10, von Lukas am 17.12.2026 freigegeben).
Termine kommen weiter aus dem Kalender-Speicher von Android (Google Kalender ohne Login). Neu ist die Schreib-Erlaubnis
`WRITE_CALENDAR`; Änderungen gleicht Android selbst mit Google ab. Keine eigenen Erinnerungen, das macht die Google-Kalender-App.
Der Kopf kommt aus core (`Kopf` mit `menue`, „Einstellungen“ hängt die Hülle an).
1. `feat/kalender-ansichten` – Modulseite, Start mit Woche, umschaltbar auf Tag, 2 Wochen und Monat, in jeder Ansicht Pfeile
   für den vorigen und nächsten Zeitraum, Knopf „Heute“ im Kopf, neuer Termin über Plus-Knopf. Farbe je Kalender aus Google,
   vergangene Termine blasser, Linie für jetzt.
2. `feat/kalender-termin` – Detailseite: Zeit, Ort (antippen öffnet Maps), Beschreibung, Kalender, Erinnerung. Sprungziel
   `termin/<id>` über `Seite(ziel = …)`, damit „Heute“ einen Termin direkt öffnen kann.
3. `feat/kalender-bearbeiten` – Termin anlegen und bearbeiten (Titel, ganztägig, Beginn, Ende, Kalender, Ort, Erinnerung,
   Beschreibung), löschen mit Rückfrage. Nur Kalender mit Schreibrecht sind wählbar.
4. `feat/kalender-auswahl` – Menü: „Kalender einblenden …“ öffnet eine Auswahlliste von unten (Häkchen und Google-Farbe je
   Kalender, gilt für Modul und „Heute“), „Gehe zu Datum …“. Einstellungsseite: Startansicht, Kalender für neue Termine,
   Wochenbeginn. Gespeichert am Handy.
5. `feat/kalender-heute` – Bereich für „Heute“ als Composable aus `feature/kalender`: schmälere Tageslinie mit Pfeilen
   (Linie und Terminliste wechseln mit, bis 7 Tage voraus, Tipp aufs Datum springt zurück), scrollbares Terminfenster mit
   antippbaren Terminen, Knopf „Woche“ öffnet die Schnellansicht von unten (Tage untereinander, Balken 6 bis 24 Uhr,
   belegt farbig, vorbei schraffiert, Tipp auf einen Tag öffnet ihn im Modul). Einbau in `HeuteSeite` macht der Thread
   für Hülle und core.

### Paket Hülle 1: Profile und Module je Profil
Plan: https://claude.ai/artifact/Th8DrqHeRUzXVoJjYEx5Ff (von Lukas freigegeben am 13.12.2026).
1. `feat/profil` – Profil fest pro Handy (Frage beim ersten Start, Übernahme aus der Heimserver-Anmeldung), Anzeige und Wechsel unter Mehr. Beim Wechsel wird die Heimserver-Anmeldung gelöscht.
2. `feat/module-anpassen` – Mehr → „Module anpassen“ (Entwurf D3): je Profil ein- und ausblenden, bis zu 3 in der Leiste mit Reihenfolge. Gespeichert am Handy. Ausgeblendete Module zeigen keine Heute-Karten; ihre Benachrichtigungen laufen vorerst weiter.
Danach (Hülle-Thread, seit 18.12.): Profil bei der Anmeldung vorauswählen statt neu fragen.

### Paket Hülle 2: Offline-Abgleich allgemein in core
Plan: https://claude.ai/artifact/4UxWnrxz2ER8Pt8JAMHMiB (Lukas: Offline-Abgleich allgemein, 13.12.2026).
1. `feat/heimserver-abgleich` – `core:daten`: Warteschlange (Anlegen, Ändern, Löschen, zusammengefasst je Datensatz), `HeimserverAbgleich` (eine Anmeldung, Warteschlange senden, dann holt jedes Modul über `Abgleicher`), gemeinsamer WorkManager-Auftrag, `AbgleichLogik.neueId()`, Zustand des Heimservers. `core:ui`: `HeimserverLeiste` (Entwurf D2). Hülle: Module melden sich in `alleAbgleicher` an, Hinweis auf „Heute“, Profilwechsel leert die Warteschlange.
2. `feat/leseliste-abgleich-core` (Leseliste-Thread) – Leseliste zieht auf core um, alte Aufträge `lese_abgleich` und `lese_abgleich_regel` werden einmalig beendet, wartende Zeilen gehen in die Warteschlange.
3. To-do auf PocketBase baut direkt darauf auf.

### Paket 5: Notizen
Plan: https://claude.ai/artifact/R6GqGf6nVLwE1zh9YroDFB (von Lukas freigegeben am 23.12.2026).
Vor dem ersten Merge muss der Teil für den Pi eingespielt sein (`1798000000_notizen.js`, `notizen.pb.js`), sonst
bricht der Abgleich aller Module ab.
1. `feat/notizen-liste` – Sammlungen und Hook, Speicher und Abgleich, Übersicht, Editor mit Formaten, Listen, Haken und
   Tabellen (`web/notiz-editor`), Archiv per Wisch, Papierkorb, Nachschlagen, Merker.
2. `feat/notizen-schnell` – Schnellnotiz über eigenes Launcher-Symbol und Kurzbefehl, „Teilen → Notiz“ mit Quelle.
3. `feat/notizen-teilen` – einzelne Notizen im Haushalt teilen.
4. `feat/notizen-suche` – Suche über alles samt Archiv, Labels.

### Paket 7: SB Home im Browser
Web-App im Konzept Heft, von Lukas am 25.12.2026 freigegeben („Ja, so bauen“). Plan:
https://claude.ai/artifact/2NHXqnTDv2vxzhJPGicPe5, Mockup: https://claude.ai/artifact/MvLMyBJ3WfdmLcSC6cc3hD.
Liegt in `web/home/`, braucht kein Release. Einmalig am Pi: Adresse in Caddy (`web/home/README.md`).
1. Rahmen, Anmelden, Aussehen und Heute mit Aufgaben.
2. To-do: Mein Tag, Listen, Geplant, Eintragen, Bearbeiten, Ziehen.
3. Notizen mit demselben Editor wie in der App.
4. Bibliothek, löst `web/bibliothek` ab, sobald die neue läuft.
5. Kalender ansehen, mit Anmeldung bei Google am Heimserver.
6. Termine anlegen, ändern und löschen.
7. Pinnwand und Suche, nach den App-PRs 62 bis 65 und deren Pi-Schritt.

Dazu in der App, nach 62 bis 65: bei jedem Öffnen holen und im Hintergrund stündlich statt alle sechs Stunden
(entschieden 25.12.2026, vorher Akku messen).
