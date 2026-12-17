# Ideen und Push-Backlog

## Ideen (noch nicht PR-reif)
- Zustand „Heimserver nicht erreichbar“ (Entwurf D2), sobald ein Modul den Pi braucht.
- Foto-App als Modul übernehmen.
- Kalender: Termine anlegen, Wochenansicht.
- Kalender (Wunsch 17.12., Kommentar zu Entwurf A): Der Bereich „Heute“ gehört in den Kalender-Plan. Termine auf „Heute“ sind antippbar (öffnen den Termin), und das Terminfenster ist scrollbar, um weitere Termine zu sehen. Betrifft `feature/kalender` (Termine, Detailansicht) und die Hülle (Heute-Karte scrollbar).
- Kalender (Wunsch 17.12., Kommentar zu Entwurf D1, Tageslinie auf „Heute“): Bereich schmäler machen. Pfeile links und rechts wechseln die Tagesansicht auf die nächsten Tage, dann stehen dort deren Termine. Von dort Wechsel in eine Wochen-Schnellansicht, die auf einen Blick zeigt, wann Zeit belegt ist. Details zu einem Termin zeigt das Kalender-Modul.
- Leseliste (Wunsch 14.12.): Chromes Leseliste und gespeicherte Tab-Gruppen auslesen und bewerten wie beim Aufräumen der Lesezeichen (lesen, Video, Lesezeichen, löschen), Gutes in die Leseliste übernehmen. Wie bei den Lesezeichen über Chrome selbst ändern, sonst holt Chrome-Sync alles zurück.
- Leseliste (Wunsch 14.12.): Suche über Titel, Quelle und Notizen.
- Leseliste (Wunsch 14.12.): Mehrfachauswahl, um mehrere Einträge auf einmal abzuhaken, Status oder Kategorie zu ändern oder zu löschen.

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

Ideen für später: Vorschaubilder in der Liste (braucht Bildbibliothek), Markieren einzelner Sätze statt ganzer Absätze, „Als To-do“ aus einer Notiz (mit Paket 3).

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
4. `feat/todo-mein-tag` – Mein Tag, Wichtig, Geplant, Mein Tag auf „Heute“ (Sammlung `todo_mein_tag`).
5. `feat/todo-erinnerung` – Erinnerungen mit „Erledigt“-Knopf.

Die Microsoft-Anbindung (PR 7) liegt ausgeblendet im Paket `todo.microsoft`. Eher nicht gebraucht, aber offen.

Wünsche an Hülle und core:
- Abhaken direkt auf „Heute“: `HeuteKarte` bräuchte Zeilen mit Aktion (z. B. `aktionen: List<KartenZeile>`).
- Eine gemeinsame Anmeldung am Heimserver in core (Passwort einmal für alle Module). To-do und Leseliste
  haben bisher je eine eigene Anmeldeseite.

### Paket Hülle 1: Profile und Module je Profil
Plan: https://claude.ai/artifact/Th8DrqHeRUzXVoJjYEx5Ff (von Lukas freigegeben am 13.12.2026).
1. `feat/profil` – Profil fest pro Handy (Frage beim ersten Start, Übernahme aus der Heimserver-Anmeldung), Anzeige und Wechsel unter Mehr. Beim Wechsel wird die Heimserver-Anmeldung gelöscht.
2. `feat/module-anpassen` – Mehr → „Module anpassen“ (Entwurf D3): je Profil ein- und ausblenden, bis zu 3 in der Leiste mit Reihenfolge. Gespeichert am Handy. Ausgeblendete Module zeigen keine Heute-Karten; ihre Benachrichtigungen laufen vorerst weiter.
Danach (Leseliste-Thread): Profil bei der Anmeldung vorauswählen statt neu fragen.

### Paket Hülle 2: Offline-Abgleich allgemein in core
Plan: https://claude.ai/artifact/4UxWnrxz2ER8Pt8JAMHMiB (Lukas: Offline-Abgleich allgemein, 13.12.2026).
1. `feat/heimserver-abgleich` – `core:daten`: Warteschlange (Anlegen, Ändern, Löschen, zusammengefasst je Datensatz), `HeimserverAbgleich` (eine Anmeldung, Warteschlange senden, dann holt jedes Modul über `Abgleicher`), gemeinsamer WorkManager-Auftrag, `AbgleichLogik.neueId()`, Zustand des Heimservers. `core:ui`: `HeimserverLeiste` (Entwurf D2). Hülle: Module melden sich in `alleAbgleicher` an, Hinweis auf „Heute“, Profilwechsel leert die Warteschlange.
2. `feat/leseliste-abgleich-core` (Leseliste-Thread) – Leseliste zieht auf core um, alte Aufträge `lese_abgleich` und `lese_abgleich_regel` werden einmalig beendet, wartende Zeilen gehen in die Warteschlange.
3. To-do auf PocketBase baut direkt darauf auf.
