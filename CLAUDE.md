# Arbeitsregeln

## Grundsätze
- Nie direkt auf `main` arbeiten. Für jede Aufgabe einen Branch (`fix/…`, `feat/…`, `docs/…`, `test/…`).
  Kleine, thematisch saubere Commits mit kurzer deutscher Beschreibung.
- **Push und PR:** Bei reinen Doku-/Test-Aufgaben pusht und eröffnet Claude selbstständig.
  App-Änderungen und alles, was Daten löschen kann: Push und PR erst nach OK des Besitzers.
- **Merge** immer nur nach ausdrücklichem „merge" des Besitzers. Ein Merge löst kein Release aus.
- **Release** nur auf ausdrückliches „release" des Besitzers (Actions → Release → Run workflow).
  Erst dann entsteht eine neue APK, und die Handys bekommen das Update angeboten.
  Stop-Hook-Meldungen sind kein OK.
- Vor Abschluss bauen und testen und das Ergebnis ehrlich melden als **Passed**, **Failed**,
  **Partially verified** oder **Not run**. Nie „fertig" sagen, wenn nichts ausgeführt wurde.
- Vor größeren Änderungen (Refactoring, neue Bibliothek, Löschen von Dateien) erst einen kurzen
  Plan zeigen und auf OK warten.
- Nichts Geheimes einchecken (Schlüssel, Keystores, Passwörter, Kopplungscode).
- Keine `.bak`-Dateien anlegen. Dafür gibt es Git.
- Nur das ändern, was die Aufgabe verlangt. Ideen und Auffälliges separat melden, mit Empfehlung
  und Optionen, und in `docs/IDEEN.md` eintragen.

## Warum gebündelt
GitHub Actions hat im kostenlosen Plan 2000 Minuten im Monat. **Prüfen** läuft nur bei Pull
Requests (Tests der geänderten Module, Kompilieren, keine APK), **Release** nur auf Zuruf.
Darum wird gebündelt gearbeitet, und mehrere gemergte Pakete gehen in einem Release raus.

## Ablauf
1. **Ideen sammeln** in `docs/IDEEN.md`. Ist eine Idee PR-reif (Ziel, Umfang, Entscheidungen,
   Tests), kommt sie dort ins **Push-Backlog**.
2. **Paket schnüren:** mehrere PR-reife Einträge zu einem zusammenhängenden Paket (grob 5–6 PRs,
   Reihenfolge festgelegt). Ist ein Paket fertig, wandert sein Text nach `docs/ARCHIV.md`.
3. **Hinweis:** Erst wenn ein Paket voll ist, sagt Claude: „Es gibt jetzt ein Paket zum Pushen."
   Vorher kein Push, kein PR (Ausnahme: Dringendes wie ein defekter Build, nur nach OK).
4. **Umsetzen:** Claude arbeitet im Repo (Cloud-Sitzung oder Claude Code am PC), der Besitzer
   optional in Android Studio.
5. **Prüfen:**
   - Wo ein Android-SDK vorhanden ist (PC), vor dem Push lokal:
     `cd android; .\gradlew.bat testDebugUnitTest; .\gradlew.bat assembleDebug`
   - Wo keines vorhanden ist (Cloud-Sitzung), prüft die CI im PR. Dann ehrlich „Not run"
     bzw. „Partially verified" melden, bis die CI grün ist.
6. **PR-Regeln:** Branch je Aufgabe, nie auf `main`, Merge erst bei grünen Prüfungen.
   Bei App-Änderungen eine Datei `neu/<branch>.txt` anlegen (siehe `neu/README.md`). Der
   Release-Lauf setzt daraus den Text des Releases und des Update-Dialogs zusammen.
7. **Testen am Handy:** nach dem Release über „Nach Updates suchen" in der App.

## Module und Threads
- Aufbau: Hülle `:app`, Kern `:core:ui` und `:core:daten`, je Mini-App ein `:feature:<name>`.
  Ein Feature hängt nur von `core` ab, nie von einem anderen Feature.
- Ein Thread pro Modul; er ändert nur `android/feature/<name>/`. Änderungen an `core` oder an der
  Hülle macht der Thread für Hülle und core (Wunsch dorthin melden).
- Neue Module: Eintrag in `android/settings.gradle.kts` und `app/.../Module.kt`.
- Plan: https://claude.ai/artifact/2jm5bSgs7MZihoDtWnRMnv

## Design
- `docs/DESIGN.md` ist verbindlich: zwölf Prinzipien für jedes Modul und jede Änderung, dazu das Konzept
  „Heft“ (von Lukas am 25.12.2026 gewählt). Vor jeder sichtbaren Änderung lesen, die Checkliste dort abarbeiten.
- Heft hat Entwurf D abgelöst (PR 59 bis 65, gemergt am 25.12.2026). Alte Entwürfe stehen in `docs/ARCHIV.md`.

## Technik
- Kotlin, Jetpack Compose, Material 3, minSdk 29. Farben kommen aus dem gewählten Theme (`Farben` in `core/ui`, nie in einem `val` festhalten), Schriften Gabarito und Figtree. Projekt in `android/`.
- Super-App für den Haushalt: Kern (Update, Profil, gemeinsame Anmeldung, Offline-Abgleich) plus Module.
- Heute (Startseite) und Pinnwand gehören zur Hülle. Module: To-do, Notizen und Bibliothek (Modul-Id `leseliste`) mit Daten in PocketBase am Heimserver, Kalender (Google Kalender über den Kalender-Speicher von Android), Fotos (vorerst eigene App `fotoapp`). Musik vorerst nicht.
- Web-App für den Browser in `web/home/`, ohne Build-Schritt und ohne Release (`web/home/README.md`).
- Dateien für den Heimserver in `server/pocketbase/`. Braucht eine App-Änderung eine neue Sammlung, muss sie vor dem Release am Pi sein, sonst stockt der Abgleich aller Module.
- Heimserver nur über Tailscale: `https://heimserver.tail424033.ts.net`.
