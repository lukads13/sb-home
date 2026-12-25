# SB Home

Die Super-App für den Haushalt Schäffer-Bartel: eine Android-App mit einer Startseite „Heute“
und mehreren Modulen (Kalender, To-do, später Fotos und Leseliste).

## Installieren
1. Neueste APK unter [Releases](https://github.com/lukads13/sb-home/releases/latest) aufs Handy laden und installieren.
2. Danach aktualisiert sich die App selbst: unter **Mehr** gibt es **Nach Updates suchen**,
   und bei jedem 10. Start sucht sie von allein. Beim ersten Update fragt Android einmalig,
   ob die App Updates installieren darf.

## Module
| Modul | Quelle | Stand |
|---|---|---|
| Heute | Startseite mit Tageslinie | Prototyp |
| Kalender | Google Kalender, über den Kalender-Speicher von Android (kein Login nötig) | Prototyp, nur lesen |
| To-do | Microsoft To Do über Microsoft Graph | nächster Schritt |
| Fotos | eigene App `fotoapp`, zieht später ein | geplant |
| Leseliste | Heimserver | geplant |

## Bauen
- Android-Projekt liegt in `android/` (in Android Studio diesen Ordner öffnen).
- Lokal: `cd android; .\gradlew.bat testDebugUnitTest; .\gradlew.bat assembleDebug`
- GitHub Actions: **Prüfen** (Tests + Debug-Build) bei jedem Pull Request,
  **Release** (signierte APK als GitHub Release) nach jedem Merge auf `main`.

## Secrets (Settings → Secrets and variables → Actions)
Es ist derselbe Signaturschlüssel wie bei der Foto-App. Die vier Werte sind identisch.

| Name | Inhalt |
|---|---|
| `KEYSTORE_BASE64` | Signaturschlüssel `fotoapp-release.jks`, Base64-kodiert, in einer Zeile |
| `KEYSTORE_PASSWORD` | Passwort des Schlüsselspeichers |
| `KEY_ALIAS` | `fotoapp` |
| `KEY_PASSWORD` | Passwort des Schlüssels |

Der Schlüssel wird nie eingecheckt. Geht er verloren, lassen sich Updates nicht mehr über die
installierte App einspielen (dann einmal deinstallieren und neu installieren).

## Lizenzen
Schriften Gabarito, Figtree und Atkinson Hyperlegible Next (Leseansicht und Notiz-Editor) unter der SIL Open Font License, siehe `docs/lizenzen/`.

## Dokumente
- [`CLAUDE.md`](CLAUDE.md): Arbeitsregeln
- [`docs/IDEEN.md`](docs/IDEEN.md): Ideen und Push-Backlog
