# Ideen und Push-Backlog

## Ideen (noch nicht PR-reif)
- Zustand „Heimserver nicht erreichbar“ (Entwurf D2), sobald ein Modul den Pi braucht.
- Foto-App als Modul übernehmen.
- Hülle (aus dem Leseliste-Backlog, 18.12.): eine gemeinsame Anmeldung am Heimserver für alle Module. Das Passwort wird einmal in der Hülle eingegeben (bei der Profilfrage oder unter Mehr → Profil), das Profil kommt dabei vorausgewählt aus `ProfilSpeicher`. Die eigenen Anmeldeseiten von Leseliste und To-do fallen weg. Betrifft Hülle, Leseliste und To-do.
- To-do im Kalender (Wunsch 17.12.): Aufgaben mit Fälligkeit erscheinen im Kalender als Kästchen (Woche, Tag, Schnellansicht auf „Heute“), umschaltbar im Menü „To-dos anzeigen“. Module kennen sich nicht, darum braucht es eine kleine Schnittstelle in core, über die ein Modul Einträge für einen Zeitraum liefert. Betrifft core, To-do und Kalender, deshalb nicht im Kalender-Paket.
- Leseliste (Wunsch 14.12.): Chromes Leseliste und gespeicherte Tab-Gruppen auslesen und bewerten wie beim Aufräumen der Lesezeichen (lesen, Video, Lesezeichen, löschen), Gutes in die Leseliste übernehmen. Wie bei den Lesezeichen über Chrome selbst ändern, sonst holt Chrome-Sync alles zurück. Dazu (Wunsch 18.12.): gespeicherte Beiträge aus Reddit und Instagram auslesen und genauso bewerten.
- Leseliste (Wunsch 14.12.): Suche über Titel, Quelle und Notizen.
- Leseliste (Wunsch 14.12.): Mehrfachauswahl, um mehrere Einträge auf einmal abzuhaken, Status oder Kategorie zu ändern oder zu löschen.
- Notizen, Paket B: aus einer Notizzeile ein verknüpftes To-do machen, Notiz aus einem To-do oder Bibliothekseintrag anlegen (mit Quelle), reine Links in die Bibliothek verschieben. Braucht kleine Verträge in core.
- Notizen, Paket C: Label „Für Claude“ gibt Notizen und To-dos zum Lesen frei.
- Notizen: Schreiben am PC im Browser, nach Paket A und B.
- Suche über alle Module mit Sammlung der Treffer als Notiz, je Modul gegliedert und verlinkt (ohne KI).
- Offline-Streifen: In To-do, Bibliothek und auf Heute verschwindet er bei jedem Verbindungsversuch kurz, dabei springt die Seite. In den Notizen behoben (`fix/notizen-editor`). Empfehlung: einmal zentral in core lösen.
- Labels nach core heben, damit auch andere Module sie nutzen. Die Sammlung `labels` am Pi ist dafür schon allgemein.
- Kühlschrank-Modus (25.12.): Ein altes Tablet in der Küche zeigt dauerhaft den gemeinsamen Tag und die Einkaufsliste. Offen: Welches Profil läuft dort, und was ist ohne Entsperren zu sehen? Privates darf nicht erscheinen.
- Einkaufsmodus (25.12.): eine To-do-Liste mit großer Schrift, der Bildschirm bleibt an, und beide sehen sofort, was schon im Wagen liegt. Braucht für „sofort“ häufigeres Holen oder eine offene Verbindung zum Pi, nur solange der Modus an ist (Akku).
- Teilen aus jeder App (25.12.): ein gemeinsames Ziel „SB Home“ statt je Modul eines. Link, Text oder Bild hineinteilen, die App schlägt das passende Modul vor. Heute gibt es schon Teilen in die Bibliothek und in die Notizen, die beiden würden zusammengelegt.
- Themenmappe (25.12.): „Silvester“ sammelt Termin, Einkauf, Rezept und Fotos auf einer Seite. Eine erste Form steckt im Konzept Heft als Sammlung an der Pinnwand (gespeicherte Suche, siehe `DESIGN.md`). Offen: auch Verknüpftes aufnehmen, das das Suchwort nicht enthält.
- Wochenrückblick (25.12.): am Sonntag eine ruhige Seite mit Erledigtem, Fotos und dem, was nächste Woche ansteht.
- Habit-Tracker (25.12.): zählt, wie viele Bücher Lukas gelesen hat, und vergleicht mit der Vorperiode (Monat, Quartal, Jahr). Die Bibliothek merkt sich bisher weder die Art „Buch“ noch, wann etwas auf „Gelesen“ gesetzt wurde. Empfehlung: das Datum bald mitspeichern, denn der Vergleich geht nur ab dem Tag, an dem es erfasst wird. Offen: Bücher als dritter Bereich der Bibliothek oder eigenes Modul, und ob weitere Gewohnheiten (z. B. Sport) dazukommen.
- Eigenes Modul für Tanken und Kilometerstände.
- Eigene Sprachaufnahme für Notizen (sehr niedrige Priorität, das Mikrofon der Tastatur reicht).

## Push-Backlog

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
