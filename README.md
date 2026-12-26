# SB Home

Die Super-App für den Haushalt Schäffer-Bartel: eine Android-App mit einer Startseite „Heute“,
einer Pinnwand und mehreren Modulen (To-do, Kalender, Notizen, Bibliothek, später Fotos). Dazu kommt dieselbe
Oberfläche im Browser. Die gemeinsamen Daten liegen auf dem Heimserver zu Hause, einem Raspberry Pi, der nur
über Tailscale erreichbar ist. Die App am Handy funktioniert auch ohne Verbindung.

## Installieren
1. Neueste APK unter [Releases](https://github.com/lukads13/sb-home/releases/latest) aufs Handy laden und installieren.
2. Danach aktualisiert sich die App selbst: in den Einstellungen gibt es **Nach Updates suchen**
   (bis v0.1.13 unter **Mehr**),
   und bei jedem 10. Start sucht sie von allein. Beim ersten Update fragt Android einmalig,
   ob die App Updates installieren darf.

## Module
Stand 26.12.2026. Veröffentlicht ist v0.1.13, in `main` liegt schon mehr.

| Modul | Daten | Stand |
|---|---|---|
| Heute | Termine und Aufgaben des Tages | am Handy, als Tagesblatt mit dem nächsten Release |
| Pinnwand | Verweise auf Einträge aller Module, gespeicherte Suchen | in `main`, braucht zuerst den Schritt am Pi |
| To-do | Heimserver, eigene und geteilte Listen | am Handy |
| Kalender | Google Kalender, über den Kalender-Speicher von Android (kein Login nötig) | am Handy, lesen und schreiben |
| Notizen | Heimserver, privat oder je Notiz geteilt | am Handy |
| Bibliothek | Heimserver, Artikel und Videos | am Handy |
| Fotos | eigene App [`fotoapp`](https://github.com/lukads13/fotoapp) | zieht später ein, bisher nur ein Hinweis |

Im Browser gibt es dieselben Module außer Fotos (`web/home`). Die Web-App ist gemergt, aber noch nicht am Pi ausgerollt.
Bis dahin läuft dort die ältere Seite nur für die Bibliothek (`web/bibliothek`).

## Aufbau des Repos
| Ordner | Inhalt |
|---|---|
| `android/` | die App: Hülle `app`, Kern `core/ui` und `core/daten`, je Modul ein `feature/…` |
| `web/home/` | Web-App für den Browser |
| `web/notiz-editor/` | Editor der Notizen, für App und Web-App |
| `web/bibliothek/` | ältere Web-App für die Bibliothek, wird abgelöst |
| `server/pocketbase/` | Migrationen und Hooks für den Heimserver |
| `neu/` | Texte für das nächste Release |
| `docs/` | Design, Ideen, Archiv, Lizenzen |

## Bauen
- Android-Projekt liegt in `android/` (in Android Studio diesen Ordner öffnen).
- Lokal: `cd android; .\gradlew.bat testDebugUnitTest; .\gradlew.bat assembleDebug`
- GitHub Actions: **Prüfen** bei jedem Pull Request (Tests der geänderten Module und der Web-App, Kompilieren, keine APK).
  **Release** (signierte APK als GitHub Release) startet nur von Hand und wartet dann auf die Freigabe des Besitzers.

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
Schriften Gabarito, Figtree und Atkinson Hyperlegible Next unter der SIL Open Font License, siehe `docs/lizenzen/`.

## Dokumente
- [`CLAUDE.md`](CLAUDE.md): Arbeitsregeln
- [`docs/DESIGN.md`](docs/DESIGN.md): Design-Prinzipien und das Konzept Heft
- [`docs/IDEEN.md`](docs/IDEEN.md): was als Nächstes kommt, offene und umgesetzte Ideen
- [`docs/ARCHIV.md`](docs/ARCHIV.md): fertige Pakete, alte Pläne, Überholtes
- [`server/pocketbase/README.md`](server/pocketbase/README.md): was die App am Heimserver braucht
- [`web/home/README.md`](web/home/README.md): Web-App bauen, prüfen und ausrollen
