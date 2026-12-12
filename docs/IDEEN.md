# Ideen und Push-Backlog

## Ideen (noch nicht PR-reif)
- Leseliste als Modul: Einträge mit Status (Neu, Gelesen, Weiterverwenden, Wiedervorlage, Nachschlagen, Bewerbung), neue Links über „Teilen → SB Home“, Titel und Vorschaubild holt der Pi.
- Profile Lukas und Juliane (fest pro Handy), Module je Profil ein- und ausblenden, bis zu 3 in der Leiste (Entwurf D3).
- Zustand „Heimserver nicht erreichbar“ (Entwurf D2), sobald ein Modul den Pi braucht.
- Foto-App als Modul übernehmen.
- Kalender: Termine anlegen, Wochenansicht.

## Push-Backlog

### Paket 1: Grundgerüst und Kalender
1. `feat/grundgeruest` – Projekt, CI (Prüfen + Release), Selbst-Update aus GitHub Releases (Knopf + jeder 10. Start), Design aus Entwurf D, Startseite „Heute“ mit Tageslinie und Terminen aus dem Kalender-Speicher von Android.

### Paket 2: Microsoft To Do
Anmeldung mit MSAL, Listen und fällige Aufgaben über Microsoft Graph, Abhaken auf „Heute“.
Voraussetzung: App-Registrierung im Microsoft-Entra-Portal (Client-ID, Weiterleitung mit Signatur-Hash).
