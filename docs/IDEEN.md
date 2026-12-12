# Ideen und Push-Backlog

## Ideen (noch nicht PR-reif)
- Profile Lukas und Juliane (fest pro Handy), Module je Profil ein- und ausblenden, bis zu 3 in der Leiste (Entwurf D3).
- Zustand „Heimserver nicht erreichbar“ (Entwurf D2), sobald ein Modul den Pi braucht.
- Foto-App als Modul übernehmen.
- Kalender: Termine anlegen, Wochenansicht.

## Push-Backlog

### Paket 1: Grundgerüst und Kalender
1. `feat/grundgeruest` – Projekt, CI (Prüfen + Release), Selbst-Update aus GitHub Releases (Knopf + jeder 10. Start), Design aus Entwurf D, Startseite „Heute“ mit Tageslinie und Terminen aus dem Kalender-Speicher von Android.

### Paket 2: Leseliste
Plan: https://claude.ai/artifact/HjrMeMaDpb732kJNBJrirw (von Lukas freigegeben am 12.12.2026).
Am Pi erledigt: PocketBase-Sammlungen `lese_eintraege` und `lese_notizen`, Hook für Titel und Vorschaubild, Konten je Profil, 540 Einträge importiert.
Anmeldung: Profil wählen und Passwort einmal eingeben, die App speichert es mit dem Android-Keystore verschlüsselt.
1. `feat/leseliste-liste` – Modul unter Mehr, Anmeldung, Liste mit Reitern je Status und Filter nach Kategorie, Original öffnen, Status per Menü ändern.
2. `feat/leseliste-teilen` – „Teilen → SB Home“ aus jeder App, Kategorie-Vorschlag, Auswahl „Wann?“.
3. `feat/leseliste-lesen` – Leseansicht hell und dunkel mit Schriftgröße (Readability4J), Original als Rückfall.
4. `feat/leseliste-notizen` – Stellen markieren, Gedanken, Notizen-Seite, teilen als Text oder Markdown.
5. `feat/leseliste-wiedervorlage` – Erinnerung (WorkManager), Hinweis auf „Heute“, Zwischenspeicher (Room) für „Heimserver nicht erreichbar“.

### Paket 3: Microsoft To Do
Anmeldung mit MSAL, Listen und fällige Aufgaben über Microsoft Graph, Abhaken auf „Heute“.
Voraussetzung: App-Registrierung im Microsoft-Entra-Portal (Client-ID, Weiterleitung mit Signatur-Hash).
